package dev.jagt.orchestrator;

import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

final class TechnologySources {

  private TechnologySources() {}

  static List<Row> rows(Path page) {
    return tableLines(DocFiles.read(page).lines().toList()).stream()
        .map(TechnologySources::cells)
        .filter(cells ->
            cells.size() == 4
                && !"technology".equals(cells.getFirst())
                && !cells.getFirst().startsWith("-"))
        .map(cells -> new Row(cells.get(0), cells.get(1), cells.get(2), cells.get(3)))
        .toList();
  }

  static List<String> prerequisiteNames(Path installation) {
    List<String> section =
        DocFiles.read(installation)
            .lines()
            .dropWhile(line -> !"## Technologies".equals(line))
            .skip(1)
            .takeWhile(line -> !line.startsWith("## "))
            .toList();
    return section.stream()
        .filter(line -> line.startsWith("|"))
        .map(line -> cells(line).getFirst())
        .filter(cell -> !"technology".equals(cell) && !cell.startsWith("-"))
        .flatMap(cell -> namesIn(cell).stream())
        .toList();
  }

  static List<String> pluginAliases(Path catalog) {
    List<String> lines = DocFiles.read(catalog).lines().toList();
    return Stream.concat(
            lines.stream()
                .dropWhile(line -> !"[plugins]".equals(line))
                .skip(1)
                .takeWhile(line -> !line.startsWith("[")),
            lines.stream()
                .dropWhile(line -> !"[libraries]".equals(line))
                .skip(1)
                .takeWhile(line -> !line.startsWith("["))
                .filter(line -> line.matches("[a-z0-9-]*plugin[a-z0-9-]* = .*")))
        .filter(line -> line.contains(" = "))
        .map(line -> line.substring(0, line.indexOf(" = ")))
        .toList();
  }

  private static List<String> tableLines(List<String> lines) {
    return lines.stream()
        .dropWhile(line -> !line.startsWith("|"))
        .takeWhile(line -> line.startsWith("|"))
        .toList();
  }

  private static List<String> cells(String line) {
    return Stream.of(line.replaceAll("^\\||\\|$", "").split("\\|")).map(String::trim).toList();
  }

  private static List<String> namesIn(String cell) {
    List<String> linked =
        Pattern.compile("\\[([^]]+)]\\(").matcher(cell).results().map(m -> m.group(1)).toList();
    return linked.isEmpty()
        ? List.of(cell.replace("`", "").replaceFirst("\\s+[\\d.]+\\+?$", ""))
        : linked;
  }

  record Row(String technology, String source, String version, String checked) {

    boolean isComplete() {
      return source.matches("https?://\\S+")
          && !version.isBlank()
          && checked.matches("\\d{4}-\\d{2}-\\d{2}");
    }

    boolean names(String name) {
      return Pattern.compile(
              "(?<![\\p{L}\\p{N}-])" + Pattern.quote(name) + "(?![\\p{L}\\p{N}-])",
              Pattern.CASE_INSENSITIVE)
          .matcher(technology)
          .find();
    }
  }
}
