package dev.jagt.orchestrator.service.git;

import dev.jagt.orchestrator.service.worktree.WorktreeNoise;
import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.PathMatcher;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.List;
import lombok.extern.slf4j.Slf4j;

/** How many files of a worktree the secret globs match: what deleting it would lose. */
@Slf4j
final class SecretFiles {

  private SecretFiles() {}

  static int count(Path worktree, List<PathMatcher> matchers) {
    if (matchers.isEmpty()) {
      return 0;
    }
    int[] hits = {0};
    try {
      Files.walkFileTree(
          worktree,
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
              Path relative = worktree.relativize(file);
              if (matchers.stream().anyMatch(matcher -> matcher.matches(relative))) {
                hits[0]++;
              }
              return FileVisitResult.CONTINUE;
            }
          });
    } catch (IOException e) {
      log.atWarn()
          .setMessage("secret scan failed")
          .addKeyValue("path", worktree)
          .addKeyValue("cause", e.toString())
          .log();
    }
    return hits[0];
  }
}
