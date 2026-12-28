package dev.jagt.orchestrator;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

final class DocFiles {

  private DocFiles() {}

  static List<Path> markdownIn(Path directory) {
    try (Stream<Path> files = Files.list(directory)) {
      return files.filter(path -> path.toString().endsWith(".md")).toList();
    } catch (IOException e) {
      throw new UncheckedIOException("cannot list " + directory, e);
    }
  }

  static String markdownJoinedIn(Path directory) {
    return markdownIn(directory).stream()
        .sorted()
        .map(DocFiles::read)
        .collect(Collectors.joining("\n"));
  }

  static Map<Path, String> contentsIn(Path directory, String suffix) {
    return filesEnding(directory, suffix).stream()
        .collect(Collectors.toMap(path -> path, DocFiles::read));
  }

  private static List<Path> filesEnding(Path directory, String suffix) {
    try (Stream<Path> files = Files.list(directory)) {
      return files.filter(path -> path.toString().endsWith(suffix)).toList();
    } catch (IOException e) {
      throw new UncheckedIOException("cannot list " + directory, e);
    }
  }

  static String read(Path file) {
    try {
      return Files.readString(file);
    } catch (IOException e) {
      throw new UncheckedIOException("cannot read " + file, e);
    }
  }

  static List<Path> specs() {
    Path specsFolder = Path.of("../openspec/specs");
    try (Stream<Path> capabilities = Files.list(specsFolder)) {
      return capabilities
          .map(capability -> capability.resolve("spec.md"))
          .filter(Files::isRegularFile)
          .toList();
    } catch (IOException e) {
      throw new UncheckedIOException("cannot list " + specsFolder, e);
    }
  }

  static List<Path> documents() {
    return Stream.concat(
            Stream.of("..", "../docs", "../docs/features", "../docs/rules", "../.claude/rules")
                .flatMap(directory -> markdownIn(Path.of(directory)).stream()),
            specs().stream())
        .toList();
  }

  static List<String> namesIn(Path directory) {
    return markdownIn(directory).stream().map(path -> path.getFileName().toString()).toList();
  }

  static List<String> trackedFiles() {
    String repository = "..";
    try {
      Process tracked = new ProcessBuilder("git", "-C", repository, "ls-files").start();
      try (Stream<String> files = tracked.inputReader().lines()) {
        return files.toList();
      }
    } catch (IOException e) {
      throw new UncheckedIOException("cannot list files tracked in " + repository, e);
    }
  }

  static List<String> specDirectories() {
    Path specsFolder = Path.of("../openspec/specs");
    try (Stream<Path> specs = Files.list(specsFolder)) {
      return specs
          .filter(Files::isDirectory)
          .map(path -> path.getFileName().toString())
          .sorted()
          .toList();
    } catch (IOException e) {
      throw new UncheckedIOException("cannot list " + specsFolder, e);
    }
  }
}
