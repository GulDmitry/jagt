package technical.maintainability.modularity;

import static java.util.stream.Collectors.toMap;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Type and package edges read from main sources, so a constant javac inlines still counts. */
final class SourceTypeGraph {

  private static final List<String> MODULES =
      List.of(
          ".",
          "statechart",
          "core",
          "usecase",
          "adapter",
          "surface",
          "mutation-scope",
          "stand",
          "guard");

  private static final Pattern PACKAGE =
      Pattern.compile("^package\\s+([\\w.]+);", Pattern.MULTILINE);
  private static final Pattern IMPORT =
      Pattern.compile("^import\\s+(static\\s+)?([\\w.]+?)(\\.\\*)?;", Pattern.MULTILINE);
  private static final Pattern QUALIFIED = Pattern.compile("\\b(?:[a-z]\\w*\\.)+[A-Z]\\w*");
  private static final Pattern TYPE_NAME = Pattern.compile("\\b[A-Z]\\w*");
  private static final Pattern NOISE =
      Pattern.compile(
          "\"\"\"(?:[^\"\\\\]|\\\\.|\"(?!\"\"))*+\"\"\"|\"(?:\\\\.|[^\"\\\\\\n])*+\""
              + "|'(?:\\\\.|[^'\\\\\\n])'"
              + "|/\\*.*?\\*/|//[^\\n]*",
          Pattern.DOTALL);

  private final Map<String, Set<String>> typeEdges;

  private SourceTypeGraph(Map<String, Set<String>> typeEdges) {
    this.typeEdges = typeEdges;
  }

  static SourceTypeGraph of(Path backend) {
    Map<String, String> sources = new TreeMap<>();
    MODULES.stream()
        .map(module -> backend.resolve(module).resolve("src/main/java"))
        .filter(Files::isDirectory)
        .forEach(root -> collect(sources, root));
    Map<String, Set<String>> edges =
        sources.entrySet().stream()
            .collect(
                toMap(
                    Map.Entry::getKey,
                    entry -> targets(entry.getKey(), entry.getValue(), sources.keySet()),
                    (first, _) -> first,
                    TreeMap::new));
    return new SourceTypeGraph(edges);
  }

  Map<String, Set<String>> classes() {
    return typeEdges;
  }

  Map<String, Set<String>> packages() {
    Map<String, Set<String>> edges = new TreeMap<>();
    typeEdges.forEach((type, targets) -> {
      Set<String> from = edges.computeIfAbsent(packageOf(type), _ -> new TreeSet<>());
      targets.stream()
          .map(SourceTypeGraph::packageOf)
          .filter(target -> !target.equals(packageOf(type)))
          .forEach(from::add);
    });
    return edges;
  }

  private static void addType(Map<String, String> sources, String fileName, String source) {
    String name = fileName.replace(".java", "");
    if ("package-info".equals(name) || "module-info".equals(name)) {
      return;
    }
    String text = withoutNoise(source);
    Matcher pkg = PACKAGE.matcher(text);
    sources.put(pkg.find() ? pkg.group(1) + "." + name : name, text);
  }

  private static Set<String> targets(String self, String text, Set<String> known) {
    Set<String> found = new TreeSet<>();
    Set<String> wildcards = new HashSet<>(Set.of(packageOf(self)));
    Matcher imports = IMPORT.matcher(text);
    while (imports.find()) {
      if (imports.group(3) != null && imports.group(1) == null) {
        wildcards.add(imports.group(2));
      } else {
        resolve(imports.group(2), known).ifPresent(found::add);
      }
    }
    String body = IMPORT.matcher(PACKAGE.matcher(text).replaceAll("")).replaceAll("");
    QUALIFIED.matcher(body).results().forEach(m -> resolve(m.group(), known).ifPresent(found::add));
    Map<String, String> byName = new HashMap<>();
    known.stream()
        .filter(type -> wildcards.contains(packageOf(type)))
        .forEach(type -> byName.put(simpleName(type), type));
    TYPE_NAME
        .matcher(body)
        .results()
        .map(m -> byName.get(m.group()))
        .filter(t -> t != null)
        .forEach(found::add);
    found.remove(self);
    return found;
  }

  private static java.util.Optional<String> resolve(String dotted, Set<String> known) {
    String candidate = dotted;
    while (candidate.contains(".")) {
      if (known.contains(candidate)) {
        return java.util.Optional.of(candidate);
      }
      candidate = candidate.substring(0, candidate.lastIndexOf('.'));
    }
    return java.util.Optional.empty();
  }

  private static String withoutNoise(String source) {
    return NOISE
        .matcher(source)
        .replaceAll(match ->
            match.group().startsWith("/")
                ? " "
                : Matcher.quoteReplacement(match.group().substring(0, 1).repeat(2)));
  }

  private static String packageOf(String type) {
    int dot = type.lastIndexOf('.');
    return dot < 0 ? "" : type.substring(0, dot);
  }

  private static String simpleName(String type) {
    return type.substring(type.lastIndexOf('.') + 1);
  }

  private static void collect(Map<String, String> sources, Path root) {
    try (Stream<Path> files =
        Files.find(root, Integer.MAX_VALUE, (path, _) -> path.toString().endsWith(".java"))) {
      for (Path file : files.toList()) {
        addType(sources, file.getFileName().toString(), Files.readString(file));
      }
    } catch (IOException e) {
      throw new UncheckedIOException("cannot read " + root, e);
    }
  }
}
