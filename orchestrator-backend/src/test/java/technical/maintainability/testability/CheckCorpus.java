package technical.maintainability.testability;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

final class CheckCorpus {

  private static final List<Path> CHECK_SOURCES =
      List.of(
          Path.of("../board/test"),
          Path.of("../board/eslint.config.js"),
          Path.of("../board/stylelint.config.js"),
          Path.of("../fitness.yml"));
  private static final List<String> TEST_ROOTS = List.of("src/test/java", "src/boardTest/java");

  private CheckCorpus() {}

  static String text() {
    return Stream.concat(CHECK_SOURCES.stream(), testRoots())
        .map(CheckCorpus::readAll)
        .collect(Collectors.joining("\n"));
  }

  static String readAll(Path path) {
    try (Stream<Path> files = Files.isDirectory(path) ? Files.walk(path) : Stream.of(path)) {
      return files
          .filter(Files::isRegularFile)
          .filter(file -> !file.toString().contains("/node_modules/"))
          .map(CheckCorpus::read)
          .collect(Collectors.joining("\n"));
    } catch (IOException e) {
      throw new UncheckedIOException("cannot read " + path, e);
    }
  }

  static boolean exists(String corpus, String id) {
    boolean prefix = id.endsWith("*");
    String needle = prefix ? id.substring(0, id.length() - 1) : id;
    for (int at = corpus.indexOf(needle); at >= 0; at = corpus.indexOf(needle, at + 1)) {
      int end = at + needle.length();
      boolean before =
          prefix ? startsDeclaration(corpus, at) : at == 0 || !isWordPart(corpus.charAt(at - 1));
      boolean after = prefix || end == corpus.length() || !isWordPart(corpus.charAt(end));
      if (before && after) {
        return true;
      }
    }
    return false;
  }

  private static Stream<Path> testRoots() {
    Path root = Path.of(".");
    try (Stream<Path> modules = Files.list(root)) {
      return Stream.concat(Stream.of(root), modules)
          .flatMap(module -> TEST_ROOTS.stream().map(module::resolve))
          .filter(Files::isDirectory)
          .toList()
          .stream();
    } catch (IOException e) {
      throw new UncheckedIOException("cannot list " + root, e);
    }
  }

  private static boolean startsDeclaration(String corpus, int at) {
    boolean quoted = at > 0 && corpus.charAt(at - 1) == '"';
    return quoted || (at >= 5 && corpus.startsWith("void ", at - 5));
  }

  private static boolean isWordPart(char c) {
    return Character.isLetterOrDigit(c) || c == '_' || c == '-';
  }

  private static String read(Path file) {
    try {
      return Files.readString(file);
    } catch (IOException e) {
      throw new UncheckedIOException("cannot read " + file, e);
    }
  }
}
