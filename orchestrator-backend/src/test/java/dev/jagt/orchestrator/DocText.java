package dev.jagt.orchestrator;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

final class DocText {

  private static final Pattern LINK = Pattern.compile("]\\(([^)\\s#]+)[^)]*\\)");
  private static final Pattern REPOSITORY_PATH =
      Pattern.compile("\"((?:\\.\\./)+[\\w.-]+/[\\w./-]+)\"");

  private DocText() {}

  static List<String> relativeLinkTargets(Path document) {
    return LINK.matcher(withoutCodeBlocks(document))
        .results()
        .map(link -> link.group(1))
        .filter(target -> !target.matches("[a-z]+:.*"))
        .toList();
  }

  static List<String> headingSlugs(Path document) {
    if (!Files.isRegularFile(document)) {
      return List.of();
    }
    return withoutCodeBlocks(document)
        .lines()
        .filter(line -> line.matches("#{1,6} .*"))
        .map(line ->
            line.replaceFirst("#+ ", "")
                .trim()
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^\\p{L}\\p{N} _-]", "")
                .replace(' ', '-'))
        .toList();
  }

  static Map<String, String> requirementTexts(Path spec) {
    return Stream.of(withoutCodeBlocks(spec).split("(?m)^### Requirement:"))
        .skip(1)
        .collect(
            Collectors.toMap(
                block -> block.lines().findFirst().orElse("").trim(),
                block ->
                    block
                        .lines()
                        .skip(1)
                        .takeWhile(line -> !line.matches("#{1,6}\\s.*"))
                        .map(String::trim)
                        .filter(line -> !line.isBlank())
                        .collect(Collectors.joining("\n")),
                (first, _) -> first,
                LinkedHashMap::new));
  }

  static String purpose(Path spec) {
    Matcher found =
        Pattern.compile("(?ms)^##[ \\t]+Purpose[ \\t]*$(.*?)(?=^#{1,2}[ \\t])")
            .matcher(DocFiles.read(spec));
    return found.find() ? found.group(1).trim() : "";
  }

  static List<String> unreachedRepositoryPaths(Path source) {
    String text = source.toString();
    Path module = Path.of(text.contains("/src/") ? text.substring(0, text.indexOf("/src/")) : "..");
    return REPOSITORY_PATH
        .matcher(DocFiles.read(source))
        .results()
        .map(literal -> literal.group(1))
        .filter(literal -> !isBuiltOutput(module.resolve(literal).normalize()))
        .filter(literal -> {
          Path target = module.resolve(literal).normalize();
          Path folder = target.getParent();
          return folder != null
              && !target.startsWith(Path.of("..", ".."))
              && Files.isDirectory(folder)
              && !Files.exists(target);
        })
        .toList();
  }

  private static boolean isBuiltOutput(Path target) {
    return List.of(target.toString().split("/")).contains("build");
  }

  static String withoutCodeBlocks(Path document) {
    return DocFiles.read(document).replaceAll("(?s)```.*?```", "");
  }

  static boolean describesInOrder(String dist, String key) {
    int from = 0;
    for (String segment : key.replaceFirst("^orchestrator\\.", "").split("\\.", 0)) {
      Matcher found =
          Pattern.compile("(?m)^\\s*#?\\s*" + Pattern.quote(segment) + ":").matcher(dist);
      if (!found.find(from)) {
        return false;
      }
      from = found.end();
    }
    return true;
  }
}
