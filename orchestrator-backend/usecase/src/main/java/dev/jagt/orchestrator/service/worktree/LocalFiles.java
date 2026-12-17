package dev.jagt.orchestrator.service.worktree;

import dev.jagt.orchestrator.service.Causes;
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

@Slf4j
public final class LocalFiles {

  private LocalFiles() {}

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
          FileIo.copyFile(projectPath.resolve(relative), target);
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
        new SimpleFileVisitor<>() {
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

  /** What a refresh did: files replaced, and tracked files left as the session has them. */
  public record Refreshed(int copied, int skipped) {}
}
