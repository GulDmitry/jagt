package dev.jagt.gradle.testsfor;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

final class FactReader {

  private static final Pattern STRING = Pattern.compile("\"([^\"\\\\\\n]+)\"");
  private static final Pattern PATH_CALL =
      Pattern.compile("(?:Path\\.of|Paths\\.get|new File)\\(\\s*((?:\"[^\"\\n]*\"\\s*,?\\s*)+)");
  private static final Pattern SUFFIX = Pattern.compile("\\.[a-z][a-z0-9]*(?:\\.[a-z]+)?");
  private static final Pattern WORD = Pattern.compile("[A-Z]\\w+");
  private static final Pattern ESCAPED_STRING = Pattern.compile("\"((?:[^\"\\\\\\n]|\\\\.)+)\"");
  private static final Pattern REGEX_SHAPE = Pattern.compile(".*(\\.\\*|\\\\\\.|\\||\\[).*");
  private static final List<String> LISTERS = List.of("ls-files", "trackedFiles", "Files.walk");

  private final Repo repo;
  private final Layout layout;
  private final Map<String, String> typeToFile;
  private final Set<String> known;
  private final Map<String, Boolean> existing = new HashMap<>();

  FactReader(Repo repo, Layout layout, List<String> files) {
    this.repo = repo;
    this.layout = layout;
    typeToFile = new HashMap<>();
    files.forEach(
        file -> typeToFile.put(Path.of(file).getFileName().toString().replace(".java", ""), file));
    known = new HashSet<>();
    repo.filesIn(List.of(".")).forEach(file -> known.addAll(Names.suffixesOf(file)));
  }

  SuiteFacts read(String file) {
    String text = String.join("\n", repo.linesOf(file));
    String unit = layout.locate(file).map(Layout.Located::module).orElse(Layout.ROOT);
    Set<String> roots = new LinkedHashSet<>();
    Set<String> suffixes = new LinkedHashSet<>();
    for (String candidate : candidates(text)) {
      if (SUFFIX.matcher(candidate).matches()) {
        suffixes.add(candidate);
      }
      resolve(layout.unitDirectory(unit), candidate).ifPresent(roots::add);
      if (!candidate.startsWith(".")) {
        resolve("", candidate).ifPresent(roots::add);
      }
    }
    Set<String> names = new HashSet<>(Names.in(text));
    names.retainAll(known);
    Set<String> references = new LinkedHashSet<>();
    WORD.matcher(text)
        .results()
        .map(word -> typeToFile.get(word.group()))
        .filter(reference -> reference != null && !reference.equals(file))
        .forEach(references::add);
    return new SuiteFacts(roots, suffixes, names, references, patterns(text), lists(text));
  }

  private static boolean lists(String text) {
    return LISTERS.stream().anyMatch(text::contains);
  }

  private static Set<String> patterns(String text) {
    Set<String> patterns = new LinkedHashSet<>();
    ESCAPED_STRING
        .matcher(text)
        .results()
        .map(literal -> literal.group(1).replace("\\\\", "\\"))
        .filter(literal -> REGEX_SHAPE.matcher(literal).matches())
        .forEach(patterns::add);
    return patterns;
  }

  private static List<String> candidates(String text) {
    List<String> candidates = new ArrayList<>();
    PATH_CALL
        .matcher(text)
        .results()
        .forEach(
            call ->
                candidates.add(
                    String.join(
                        "/",
                        STRING.matcher(call.group(1)).results().map(m -> m.group(1)).toList())));
    STRING.matcher(text).results().forEach(literal -> candidates.add(literal.group(1)));
    return candidates;
  }

  private Optional<String> resolve(String directory, String candidate) {
    if (candidate.isBlank() || candidate.startsWith("/") || candidate.contains(" ")) {
      return Optional.empty();
    }
    Path joined = Path.of(directory).resolve(candidate).normalize();
    String resolved = joined.toString().replace('\\', '/');
    if (resolved.startsWith("..")) {
      return Optional.empty();
    }
    boolean exists =
        existing.computeIfAbsent(resolved, found -> repo.exists(found.isEmpty() ? "." : found));
    return exists ? Optional.of(resolved) : Optional.empty();
  }
}
