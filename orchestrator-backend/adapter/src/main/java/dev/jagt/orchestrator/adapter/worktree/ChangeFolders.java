package dev.jagt.orchestrator.adapter.worktree;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import java.util.stream.Stream;

/** The open and archived change folders under an openspec changes directory. */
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
}
