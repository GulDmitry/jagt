package dev.jagt.orchestrator.service.role.folder;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

/** The role folders under {@code roles/} and the files each one holds. */
public final class RoleFolders {

  private RoleFolders() {}

  public static List<String> readersIn(Path roles) {
    if (!Files.isDirectory(roles)) {
      return List.of();
    }
    try (Stream<Path> found = Files.list(roles)) {
      return found
          .filter(Files::isDirectory)
          .filter(folder -> files(folder).isEmpty())
          .filter(folder ->
              Files.exists(folder.resolve("brief.md"))
                  || Files.exists(folder.resolve("brief.md.dist")))
          .map(folder -> folder.getFileName().toString())
          .sorted()
          .toList();
    } catch (IOException unread) {
      throw new UncheckedIOException("cannot list " + roles, unread);
    }
  }

  public static List<Path> files(Path folder) {
    return Stream.of("role.yml", "role.yml.dist")
        .map(folder::resolve)
        .filter(Files::exists)
        .toList();
  }

  public static List<Path> folders(Path roles) {
    if (!Files.isDirectory(roles)) {
      return List.of();
    }
    try (Stream<Path> found = Files.list(roles)) {
      return found
          .filter(Files::isDirectory)
          .filter(folder -> !files(folder).isEmpty())
          .sorted()
          .toList();
    } catch (IOException unread) {
      throw new UncheckedIOException("cannot list " + roles, unread);
    }
  }
}
