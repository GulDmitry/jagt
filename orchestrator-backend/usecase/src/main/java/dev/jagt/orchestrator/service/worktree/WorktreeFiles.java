package dev.jagt.orchestrator.service.worktree;

import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.task.plan.Artifact;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.FileSystems;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.PathMatcher;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.FileSystemUtils;

/**
 * The files a fresh worktree needs that git does not carry, and jagt's own plumbing kept out of git
 * status.
 */
@Slf4j
public final class WorktreeFiles {

  /**
   * Written into every worktree jagt cuts, whatever the runtime: a checkout carrying none is not
   * jagt's.
   */
  public static final List<String> OWN_FILES =
      Stream.concat(Stream.of(".jagt"), Artifact.fileNames().stream()).toList();

  /**
   * Kept out of git by the project, so a fresh worktree lacks them; copied when present, never over
   * a tracked file.
   */
  public static final List<String> PROJECT_FILES =
      List.of(
          ".run",
          ".idea/runConfigurations",
          ".idea/dataSources.xml",
          ".idea/dataSources.local.xml",
          ".idea/dataSources",
          ".vscode/launch.json",
          ".vscode/settings.json",
          ".vscode/tasks.json");

  private WorktreeFiles() {}

  /**
   * What jagt writes into a worktree whatever the checkout already holds, the active runtime's own
   * files included. The copy is that worktree's, not the project's, so a commit must not carry it
   * back.
   */
  public static List<String> generated(AgentRuntime runtime) {
    return Stream.concat(OWN_FILES.stream(), runtime.generatedFiles().stream()).distinct().toList();
  }

  /**
   * Keeps orchestrator plumbing out of `git status` in every worktree of the project. info/exclude
   * only affects untracked files, so a project's own tracked instruction files are unaffected.
   */
  public static void excludeOrchestratorPlumbing(Path gitCommonDir, AgentRuntime runtime) {
    Stream<String> plumbing =
        Stream.of("mcp_client.js", AgentRuntime.SYSTEM_KNOWLEDGE_FILE, ".jagt/");
    List<String> entries =
        Stream.of(
                plumbing,
                Artifact.excludePatterns().stream(),
                runtime.statusExclusions().stream(),
                PROJECT_FILES.stream())
            .flatMap(names -> names)
            .distinct()
            .toList();
    try {
      Path exclude = gitCommonDir.resolve("info").resolve("exclude");
      Files.createDirectories(exclude.getParent());
      String current = Files.exists(exclude) ? Files.readString(exclude) : "";
      StringBuilder additions = new StringBuilder();
      for (String entry : entries) {
        if (current.lines().noneMatch(entry::equals)) {
          additions.append(entry).append('\n');
        }
      }
      if (!additions.isEmpty()) {
        Files.writeString(
            exclude,
            current.isEmpty() || current.endsWith("\n")
                ? current + additions
                : current + "\n" + additions);
      }
    } catch (IOException e) {
      throw new UncheckedIOException("Cannot update git info/exclude in " + gitCommonDir, e);
    }
  }

  /**
   * Best-effort; an absent path is a no-op, and a file the worktree already holds is tracked, so it
   * stays.
   */
  public static void copyProjectFiles(Path projectPath, Path worktreePath, List<String> paths) {
    for (String path : paths) {
      copyTree(projectPath.resolve(path), worktreePath.resolve(path), worktreePath);
    }
  }

  /**
   * Gitignored local files the run configs reference but git omits. Best-effort; heavy directories
   * skipped. Anything already in a fresh worktree came out of the checkout, so it is tracked and
   * overwriting starts the worktree dirty.
   */
  public static void copyLocalFiles(Path projectPath, Path worktreePath, List<String> globs) {
    try {
      for (Path relative : localFiles(projectPath, globs)) {
        Path target = worktreePath.resolve(relative);
        if (!Files.exists(target)) {
          copyFile(projectPath.resolve(relative), target);
        }
      }
    } catch (IOException e) {
      log.atWarn()
          .setMessage("local file scan failed")
          .addKeyValue("path", projectPath)
          .addKeyValue("cause", Causes.of(e))
          .log();
    }
  }

  /** What a refresh did: files replaced, and tracked files left as the session has them. */
  public record Refreshed(int copied, int skipped) {}

  /**
   * The same files again, each replacing what the worktree holds unless {@code tracked} names it,
   * where the session's edit stays. Fails loudly: a refresh that dropped a file must not read as
   * finished.
   */
  public static Refreshed refreshLocalFiles(
      Path projectPath, Path worktreePath, List<String> globs, Set<String> tracked) {
    int copied = 0;
    int skipped = 0;
    try {
      for (Path relative : localFiles(projectPath, globs)) {
        if (tracked.contains(relative.toString())) {
          skipped++;
          continue;
        }
        Path target = worktreePath.resolve(relative);
        Files.createDirectories(target.getParent());
        Files.copy(projectPath.resolve(relative), target, StandardCopyOption.REPLACE_EXISTING);
        copied++;
      }
    } catch (IOException e) {
      throw new UncheckedIOException("Cannot refresh local files from " + projectPath, e);
    }
    return new Refreshed(copied, skipped);
  }

  private static List<Path> localFiles(Path projectPath, List<String> globs) throws IOException {
    var matchers = localFileMatchers(globs);
    List<Path> found = new ArrayList<>();
    if (matchers.isEmpty()) {
      return found;
    }
    Files.walkFileTree(
        projectPath,
        new SimpleFileVisitor<Path>() {
          @Override
          public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
            String name = dir.getFileName().toString();
            return WorktreeNoise.UNWALKED.contains(name) || WorktreeNoise.isResidue(name)
                ? FileVisitResult.SKIP_SUBTREE
                : FileVisitResult.CONTINUE;
          }

          @Override
          public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
            Path relative = projectPath.relativize(file);
            if (matchers.stream().anyMatch(m -> m.matches(relative))) {
              found.add(relative);
            }
            return FileVisitResult.CONTINUE;
          }
        });
    return found;
  }

  /**
   * The patterns as matchers against a repository-relative path. A {@code **}{@code /} prefix ALSO
   * matches at the root: Java's glob wants a directory component there, so "any .env" would skip a
   * single-module repository's.
   */
  public static List<PathMatcher> localFileMatchers(List<String> globs) {
    return (globs == null ? List.<String>of() : globs)
        .stream()
            .filter(glob -> glob != null && !glob.isBlank())
            .map(String::strip)
            .flatMap(glob ->
                glob.startsWith("**/")
                    ? Stream.of(glob, glob.substring("**/".length()))
                    : Stream.of(glob))
            .map(glob -> FileSystems.getDefault().getPathMatcher("glob:" + glob))
            .toList();
  }

  public static java.util.Optional<String> firstMatching(List<String> globs, List<String> paths) {
    List<PathMatcher> matchers = localFileMatchers(globs);
    return paths.stream()
        .filter(path -> matchers.stream().anyMatch(glob -> glob.matches(Path.of(path))))
        .findFirst();
  }

  /**
   * The file's content, or empty when it is not there — an absent relay file is the normal first
   * case.
   */
  public static java.util.Optional<String> read(Path file) {
    if (!Files.isRegularFile(file)) {
      return java.util.Optional.empty();
    }
    try {
      return java.util.Optional.of(Files.readString(file));
    } catch (IOException e) {
      log.atWarn()
          .setMessage("file read failed")
          .addKeyValue("path", file)
          .addKeyValue("cause", Causes.of(e))
          .log();
      return java.util.Optional.empty();
    }
  }

  /** Fails loudly: unlike a read, a write that did not happen is not something to shrug at. */
  public static void write(Path file, String content) {
    try {
      Files.writeString(file, content);
    } catch (IOException e) {
      throw new UncheckedIOException("Cannot write " + file, e);
    }
  }

  /** Fails loudly: the folder these come from may be deleted next. */
  public static void copyFiles(Path from, Path to, List<String> names) {
    for (String name : names) {
      if (Files.isRegularFile(from.resolve(name))) {
        try {
          Files.copy(from.resolve(name), to.resolve(name), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
          throw new UncheckedIOException("Cannot copy " + name + " to " + to, e);
        }
      }
    }
  }

  /** Fails loudly: a folder that stays is a task's leftover nobody else will delete. */
  public static void deleteTree(Path dir) {
    try {
      FileSystemUtils.deleteRecursively(dir);
    } catch (IOException e) {
      throw new UncheckedIOException("Cannot delete " + dir, e);
    }
  }

  private static void copyTree(Path source, Path target, Path worktreePath) {
    if (Files.isRegularFile(source)) {
      copyAbsent(source, target);
      return;
    }
    if (!Files.isDirectory(source)) {
      return;
    }
    try (var files = Files.walk(source)) {
      files.forEach(from -> {
        Path to = target.resolve(source.relativize(from));
        if (Files.isDirectory(from)) {
          mkdirs(to);
        } else {
          copyAbsent(from, to);
        }
      });
    } catch (IOException e) {
      log.atWarn()
          .setMessage("file copy failed")
          .addKeyValue("from", source)
          .addKeyValue("to", worktreePath)
          .addKeyValue("cause", Causes.of(e))
          .log();
    }
  }

  private static void copyAbsent(Path from, Path to) {
    if (!Files.exists(to)) {
      copyFile(from, to);
    }
  }

  private static void copyFile(Path from, Path to) {
    try {
      Files.createDirectories(to.getParent());
      Files.copy(from, to, StandardCopyOption.REPLACE_EXISTING);
    } catch (IOException e) {
      log.atWarn()
          .setMessage("file copy failed")
          .addKeyValue("from", from)
          .addKeyValue("to", to)
          .addKeyValue("cause", Causes.of(e))
          .log();
    }
  }

  private static void mkdirs(Path dir) {
    try {
      Files.createDirectories(dir);
    } catch (IOException e) {
      log.atWarn()
          .setMessage("directory create failed")
          .addKeyValue("path", dir)
          .addKeyValue("cause", Causes.of(e))
          .log();
    }
  }
}
