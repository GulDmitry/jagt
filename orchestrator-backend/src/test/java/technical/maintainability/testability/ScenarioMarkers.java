package technical.maintainability.testability;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;

record ScenarioMarkers(String id, String file) {

  private static final Map<String, Pattern> BY_EXTENSION =
      Map.of(
          ".java", Pattern.compile("@Tag\\(\"scenario:([^\"\\s]+)\"\\)"),
          ".js", Pattern.compile("(?m)^\\s*// scenario: (\\S+)"),
          ".bats", Pattern.compile("(?m)^\\s*# scenario: (\\S+)"),
          ".yml", Pattern.compile("(?m)^\\s*# scenario: (\\S+)"));

  static List<ScenarioMarkers> in(String file, String text) {
    return BY_EXTENSION.entrySet().stream()
        .filter(entry -> file.endsWith(entry.getKey()))
        .flatMap(entry -> entry.getValue().matcher(text).results())
        .map(found -> new ScenarioMarkers(found.group(1), file))
        .toList();
  }

  static List<ScenarioMarkers> in(Path repository) {
    List<ScenarioMarkers> markers = new ArrayList<>();
    for (String file : files(repository)) {
      Path path = repository.resolve(file);
      if (BY_EXTENSION.keySet().stream().anyMatch(file::endsWith) && Files.isRegularFile(path)) {
        markers.addAll(in(file, read(path)));
      }
    }
    return markers;
  }

  private static List<String> files(Path repository) {
    try {
      Process listed =
          new ProcessBuilder(
                  "git",
                  "-C",
                  repository.toString(),
                  "ls-files",
                  "--cached",
                  "--others",
                  "--exclude-standard")
              .start();
      try (Stream<String> lines = listed.inputReader().lines()) {
        return lines.toList();
      }
    } catch (IOException e) {
      throw new UncheckedIOException("cannot list the files of " + repository, e);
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
