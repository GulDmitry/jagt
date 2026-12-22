package dev.jagt.orchestrator.eval;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;

final class RoleCases {

  private static final String ROLE = "eval.role";
  private static final String PREFIXES = "eval.cases";

  private RoleCases() {}

  static <T> List<T> of(String role, Function<String, T> parse) {
    Path folder = Path.of("..", "roles", System.getProperty(ROLE, role));
    return in(parse, prefixes(), folder.resolve("eval"), folder.resolve("eval.local"));
  }

  static List<String> prefixes() {
    return Stream.of(System.getProperty(PREFIXES, "").split(","))
        .map(String::strip)
        .filter(prefix -> !prefix.isEmpty())
        .toList();
  }

  static <T> List<T> in(Function<String, T> parse, List<String> prefixes, Path... directories) {
    List<Path> all =
        Stream.of(directories).flatMap(directory -> cases(directory).stream()).toList();
    List<String> unmatched =
        prefixes.stream()
            .filter(prefix -> all.stream().noneMatch(file -> named(file, prefix)))
            .toList();
    if (!unmatched.isEmpty()) {
      throw new IllegalArgumentException(
          "eval.cases " + unmatched + " match no eval case file (<prefix>-*.yml)");
    }
    return all.stream()
        .filter(file -> prefixes.isEmpty() || prefixes.stream().anyMatch(p -> named(file, p)))
        .map(file -> parse.apply(read(file)))
        .toList();
  }

  private static boolean named(Path file, String prefix) {
    return file.getFileName().toString().startsWith(prefix + "-");
  }

  private static List<Path> cases(Path directory) {
    if (!Files.isDirectory(directory)) {
      return List.of();
    }
    try (Stream<Path> files = Files.list(directory)) {
      return files.filter(file -> file.getFileName().toString().endsWith(".yml")).sorted().toList();
    } catch (IOException unreadable) {
      throw new UncheckedIOException("the role's eval cases unreadable: " + directory, unreadable);
    }
  }

  private static String read(Path file) {
    try {
      return Files.readString(file);
    } catch (IOException unreadable) {
      throw new UncheckedIOException("cannot read " + file, unreadable);
    }
  }
}
