package technical.maintainability.testability;

import fitness.core.Fitness;
import fitness.core.FitnessFunction;
import fitness.core.Measurement;
import fitness.core.Project;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class DesignRuleChecksFitness implements Fitness {

  private static final List<Path> DOCS =
      List.of(
          Path.of("../docs/rules/design.md"),
          Path.of("../docs/rules/design-elements.md"),
          Path.of("../docs/rules/design/ux.md"));
  private static final List<Path> CHECK_SOURCES =
      List.of(
          Path.of("../board/test"),
          Path.of("../board/eslint.config.js"),
          Path.of("../board/stylelint.config.js"),
          Path.of("../fitness.yml"));
  private static final List<String> TEST_ROOTS = List.of("src/test/java", "src/boardTest/java");
  private static final Pattern MARKER = Pattern.compile("(?s)<!--\\s*check:\\s*(.+?)\\s*-->");
  private static final Pattern LIST_ITEM = Pattern.compile("^(?:- |\\d+\\. ).*");
  private static final Pattern REASON = Pattern.compile("none:\\s*\\S+(?:\\s+\\S+){2,}");

  @Override
  public Measurement measure(FitnessFunction function, Project project) {
    String corpus =
        Stream.concat(CHECK_SOURCES.stream(), testRoots())
            .map(DesignRuleChecksFitness::readAll)
            .collect(Collectors.joining("\n"));
    List<String> findings = new ArrayList<>();
    for (Path doc : DOCS) {
      findings.addAll(
          findings(doc.getFileName().toString(), readAll(doc), id -> exists(corpus, id)));
    }
    return Measurement.of(findings);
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

  static List<String> findings(String doc, String text, Predicate<String> exists) {
    List<String> findings = new ArrayList<>();
    for (List<String> block : blocks(text.lines().toList())) {
      String label = doc + ": " + block.get(0).strip();
      Matcher marker = MARKER.matcher(String.join("\n", block));
      if (marker.find()) {
        findings.addAll(markerFindings(marker.group(1), label, exists));
      } else {
        findings.add("no check marker, " + label);
      }
    }
    return findings;
  }

  private static List<String> markerFindings(String value, String label, Predicate<String> exists) {
    if (value.startsWith("none")) {
      return REASON.matcher(value).matches()
          ? List.of()
          : List.of("none without a reason, " + label);
    }
    return Arrays.stream(value.split(","))
        .map(String::strip)
        .filter(id -> !exists.test(id))
        .map(id -> "check '" + id + "' not found, " + label)
        .toList();
  }

  static List<List<String>> blocks(List<String> lines) {
    List<List<String>> blocks = new ArrayList<>();
    List<String> current = new ArrayList<>();
    for (String line : lines) {
      if (line.isBlank() || line.startsWith("#") || line.startsWith("[←")) {
        flush(blocks, current);
      } else {
        if (startsBlock(current, line)) {
          flush(blocks, current);
        }
        current.add(line);
      }
    }
    flush(blocks, current);
    return blocks;
  }

  private static boolean startsBlock(List<String> current, String line) {
    if (current.isEmpty() || line.startsWith("<!--") || inComment(current)) {
      return false;
    }
    boolean table = current.get(0).startsWith("|");
    return LIST_ITEM.matcher(line).matches() || line.startsWith("|") != table;
  }

  private static boolean inComment(List<String> current) {
    String text = String.join("\n", current);
    return text.lastIndexOf("<!--") > text.lastIndexOf("-->");
  }

  private static void flush(List<List<String>> blocks, List<String> current) {
    if (!current.isEmpty()) {
      blocks.add(List.copyOf(current));
      current.clear();
    }
  }

  private static boolean exists(String corpus, String id) {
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

  private static boolean startsDeclaration(String corpus, int at) {
    boolean quoted = at > 0 && corpus.charAt(at - 1) == '"';
    return quoted || (at >= 5 && corpus.startsWith("void ", at - 5));
  }

  private static boolean isWordPart(char c) {
    return Character.isLetterOrDigit(c) || c == '_' || c == '-';
  }

  private static String readAll(Path path) {
    try (Stream<Path> files = Files.isDirectory(path) ? Files.walk(path) : Stream.of(path)) {
      return files
          .filter(Files::isRegularFile)
          .filter(file -> !file.toString().contains("/node_modules/"))
          .map(DesignRuleChecksFitness::read)
          .collect(Collectors.joining("\n"));
    } catch (IOException e) {
      throw new UncheckedIOException("cannot read " + path, e);
    }
  }

  private static String read(Path file) {
    try {
      return Files.readString(file);
    } catch (IOException e) {
      throw new UncheckedIOException("cannot read " + file, e);
    }
  }
}
