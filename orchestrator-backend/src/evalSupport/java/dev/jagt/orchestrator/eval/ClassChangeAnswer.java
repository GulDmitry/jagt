package dev.jagt.orchestrator.eval;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** The cause and the files a model wrote for a case, each file by its path. */
public record ClassChangeAnswer(String rootCause, Map<String, String> files) {

  /** What the answer lacks of what the case expects; empty where it holds. */
  public List<String> problems(ClassChangeCase expected) {
    return Stream.of(
            rootCause.isBlank() ? "no root cause" : "",
            outside(expected),
            files.entrySet().stream()
                    .anyMatch(file ->
                        expected.path().matcher(file.getKey()).find()
                            && expected.pattern().matcher(file.getValue()).find())
                ? ""
                : "no file matching " + expected.path() + " says " + expected.pattern())
        .filter(problem -> !problem.isEmpty())
        .toList();
  }

  private String outside(ClassChangeCase expected) {
    return files.keySet().stream()
        .filter(file ->
            expected.paths().stream()
                .noneMatch(path -> path.endsWith("/") ? file.startsWith(path) : file.equals(path)))
        .findFirst()
        .map(file -> file + " is outside the paths")
        .orElse("");
  }
}
