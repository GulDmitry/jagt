package dev.jagt.orchestrator.adapter.worktree;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import java.util.stream.Stream;
import org.springframework.util.FileSystemUtils;

/**
 * The open and archived change folders under an openspec changes directory, and a trial copy of
 * one.
 */
final class ChangeFolders {

  /** An archived change is named YYYY-MM-DD followed by its change name. */
  private static final int ARCHIVE_DATE = "2026-01-01-".length();

  private ChangeFolders() {}

  static List<String> open(Path changes, String change) {
    return names(changes, name -> !"archive".equals(name) && isOf(name, change));
  }

  static boolean archived(Path changes, String change) {
    return !names(
            changes.resolve("archive"),
            name -> name.length() > ARCHIVE_DATE && isOf(name.substring(ARCHIVE_DATE), change))
        .isEmpty();
  }

  /**
   * A later round opens the change with a -2 suffix. The first is archived under its own name; a
   * change may carry a slug and the key in any case.
   */
  private static boolean isOf(String name, String change) {
    String lower = name.toLowerCase(Locale.ROOT);
    return lower.equals(change) || lower.startsWith(change + "-");
  }

  private static List<String> names(Path directory, Predicate<String> wanted) {
    if (!Files.isDirectory(directory)) {
      return List.of();
    }
    try (Stream<Path> entries = Files.list(directory)) {
      return entries
          .filter(Files::isDirectory)
          .map(entry -> entry.getFileName().toString())
          .filter(wanted)
          .sorted()
          .toList();
    } catch (IOException e) {
      throw new UncheckedIOException("cannot list " + directory, e);
    }
  }

  /**
   * A throwaway copy of an `openspec` folder holding one change, where `archive` can be tried
   * without touching the worktree.
   */
  static final class Trial implements AutoCloseable {

    private final Path root;

    private Trial(Path root) {
      this.root = root;
    }

    static Trial of(Path openspec, String change) throws IOException {
      Path root = Files.createTempDirectory("jagt-openspec-trial");
      Path changes = openspec.resolve("changes");
      try {
        Path target = Files.createDirectory(root.resolve(openspec.getFileName().toString()));
        Files.walkFileTree(
            openspec,
            new SimpleFileVisitor<>() {
              @Override
              public FileVisitResult preVisitDirectory(
                  Path directory, BasicFileAttributes attributes) throws IOException {
                if (changes.equals(directory.getParent())
                    && !change.equals(directory.getFileName().toString())) {
                  return FileVisitResult.SKIP_SUBTREE;
                }
                Files.createDirectories(target.resolve(openspec.relativize(directory).toString()));
                return FileVisitResult.CONTINUE;
              }

              @Override
              public FileVisitResult visitFile(Path file, BasicFileAttributes attributes)
                  throws IOException {
                Files.copy(file, target.resolve(openspec.relativize(file).toString()));
                return FileVisitResult.CONTINUE;
              }
            });
      } catch (IOException e) {
        FileSystemUtils.deleteRecursively(root);
        throw e;
      }
      return new Trial(root);
    }

    /** The folder to run the CLI in: the one holding the copied `openspec`. */
    Path directory() {
      return root;
    }

    @Override
    public void close() throws IOException {
      FileSystemUtils.deleteRecursively(root);
    }
  }
}
