package dev.jagt.orchestrator.board;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.DirectoryNotEmptyException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import org.springframework.util.FileSystemUtils;

final class BoardRootModel {

  static final Path ROOT = createRoot("board-root");

  private static final int DELETE_ATTEMPTS = 5;
  private static final int LAST_ATTEMPT = 1;

  private BoardRootModel() {}

  private static Path createRoot(String prefix) {
    try {
      Path created = Files.createTempDirectory(prefix);
      nameTheProjectsTheBoardOffers(created);
      return created;
    } catch (IOException e) {
      throw new UncheckedIOException("cannot create the board root " + prefix, e);
    }
  }

  static void reset() throws IOException {
    try (var entries = Files.newDirectoryStream(ROOT)) {
      for (Path entry : entries) {
        removeTestAddedFiles(entry);
      }
    }
    nameTheProjectsTheBoardOffers(ROOT);
  }

  private static void nameTheProjectsTheBoardOffers(Path folder) throws IOException {
    try (var shipped = Files.newDirectoryStream(Path.of(".."), "*.dist")) {
      for (Path file : shipped) {
        replaceAtomically(file, folder.resolve(file.getFileName()));
      }
    }
    try (var shipped = Files.walk(Path.of("..", "roles"))) {
      for (Path file : shipped.filter(path -> path.toString().endsWith(".dist")).toList()) {
        Path target = folder.resolve(Path.of("..").relativize(file));
        Files.createDirectories(target.getParent());
        replaceAtomically(file, target);
      }
    }
    Path written = folder.resolve("jagt.yml.tmp");
    Files.writeString(
        written,
        """
        orchestrator:
          projects:
            beta: {path: "%s", baseBranch: origin/main, deployBranch: dev}
            alpha: {path: "%s", baseBranch: origin/main, deployBranch: dev}
          autoReview: {enabled: true}
          roles:
            code-reviewer: {enabled: false}
        """
            .formatted(folder.resolve("beta"), folder.resolve("alpha")));
    Files.move(written, folder.resolve("jagt.yml"), StandardCopyOption.ATOMIC_MOVE);
  }

  private static void replaceAtomically(Path source, Path target) throws IOException {
    Path staged = target.resolveSibling(target.getFileName() + ".tmp");
    Files.copy(source, staged, StandardCopyOption.REPLACE_EXISTING);
    Files.move(staged, target, StandardCopyOption.ATOMIC_MOVE);
  }

  private static boolean shipped(Path file) {
    String name = file.getFileName().toString();
    return name.endsWith(".dist") || "jagt.yml".equals(name) || "jagt.log".equals(name);
  }

  private static void removeTestAddedFiles(Path entry) throws IOException {
    if (Files.isDirectory(entry) && "roles".equals(entry.getFileName().toString())) {
      try (var files = Files.walk(entry)) {
        for (Path file : files.filter(Files::isRegularFile).filter(f -> !shipped(f)).toList()) {
          Files.delete(file);
        }
      }
    } else if (!shipped(entry)) {
      deleteTree(entry, DELETE_ATTEMPTS);
    }
  }

  // the live Master job can still write into a task folder while it is deleted
  private static void deleteTree(Path entry, int attemptsLeft) throws IOException {
    try {
      FileSystemUtils.deleteRecursively(entry);
    } catch (DirectoryNotEmptyException lateWrite) {
      if (attemptsLeft <= LAST_ATTEMPT) {
        throw lateWrite;
      }
      deleteTree(entry, attemptsLeft - 1);
    }
  }
}
