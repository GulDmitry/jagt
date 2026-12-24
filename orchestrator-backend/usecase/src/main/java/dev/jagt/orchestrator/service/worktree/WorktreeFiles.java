package dev.jagt.orchestrator.service.worktree;

import dev.jagt.orchestrator.port.agent.role.AgentFiles;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.task.plan.Artifact;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.List;
import java.util.stream.Stream;
import lombok.extern.slf4j.Slf4j;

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
  public static List<String> generated(AgentFiles runtime) {
    return Stream.concat(OWN_FILES.stream(), runtime.generatedFiles().stream()).distinct().toList();
  }

  /**
   * Keeps orchestrator plumbing out of `git status` in every worktree of the project. info/exclude
   * only affects untracked files, so a project's own tracked instruction files are unaffected.
   */
  public static void excludeOrchestratorPlumbing(Path gitCommonDir, AgentFiles runtime) {
    Stream<String> plumbing = Stream.of("mcp_client.js", AgentFiles.KNOWLEDGE_FILE, ".jagt/");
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
        FileIo.write(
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

  /**
   * The folders the project's install filled, cloned link for link into the worktree; a file the
   * worktree already holds stays. A name outside the project is refused, a folder the install did
   * not fill is skipped.
   */
  public static void cloneFolders(Path projectPath, Path worktreePath, List<String> folders) {
    for (String folder : folders) {
      Path relative = Path.of(folder).normalize();
      if (relative.isAbsolute() || relative.startsWith("..") || relative.toString().isEmpty()) {
        throw new IllegalArgumentException(
            "installFolders names '" + folder + "', which is no folder inside the project");
      }
      Path source = projectPath.resolve(relative);
      if (!Files.isDirectory(source, LinkOption.NOFOLLOW_LINKS)) {
        log.atWarn()
            .setMessage("install folder absent")
            .addKeyValue("path", source)
            .addKeyValue("cause", "no directory after the install")
            .addKeyValue("effect", "nothing cloned from it")
            .log();
        continue;
      }
      cloneTree(source, worktreePath.resolve(relative));
    }
  }

  private static void cloneTree(Path source, Path target) {
    try {
      Files.walkFileTree(
          source,
          new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs)
                throws IOException {
              Files.createDirectories(target.resolve(source.relativize(dir).toString()));
              return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs)
                throws IOException {
              Path to = target.resolve(source.relativize(file).toString());
              if (!Files.exists(to, LinkOption.NOFOLLOW_LINKS)) {
                Files.copy(file, to, StandardCopyOption.COPY_ATTRIBUTES, LinkOption.NOFOLLOW_LINKS);
              }
              return FileVisitResult.CONTINUE;
            }
          });
    } catch (IOException e) {
      throw new UncheckedIOException("Cannot clone " + source + " to " + target, e);
    }
  }

  private static void copyTree(Path source, Path target, Path worktreePath) {
    if (Files.isRegularFile(source)) {
      FileIo.copyAbsent(source, target);
      return;
    }
    if (!Files.isDirectory(source)) {
      return;
    }
    try (var files = Files.walk(source)) {
      files.forEach(from -> {
        Path to = target.resolve(source.relativize(from));
        if (Files.isDirectory(from)) {
          FileIo.mkdirs(to);
        } else {
          FileIo.copyAbsent(from, to);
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
}
