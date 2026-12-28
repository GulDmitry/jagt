package dev.jagt.gradle.testsfor;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class TestTasks {

  private static final Pattern TASK =
      Pattern.compile("tasks\\.register\\('([\\w-]+)',\\s*Test\\)");
  private static final Pattern CLASSES =
      Pattern.compile("testClassesDirs = sourceSets\\.(\\w+)\\.");
  private static final Pattern FILTER = Pattern.compile("includeTestsMatching '\\*(\\w+)'");
  private static final Pattern BY_NAME = Pattern.compile("ext\\.testsForByName\\s*=\\s*true");
  private static final Pattern CROSSING =
      Pattern.compile("ext\\.testsForCrossing\\s*=\\s*\\[([^\\]]*)]");
  private static final Pattern CROSSED = Pattern.compile("'([^']+)'\\s*:\\s*'(\\w+)'");

  private final List<Task> tasks = new ArrayList<>();
  private final Layout layout;

  TestTasks(Repo repo, Layout layout) {
    this.layout = layout;
    String directory = layout.inBackend("build-logic/src/main/groovy");
    for (String file : repo.filesIn(List.of(directory))) {
      String text = String.join("\n", repo.linesOf(file));
      Matcher starts = TASK.matcher(text);
      List<int[]> spans = new ArrayList<>();
      while (starts.find()) {
        spans.add(new int[] {starts.start(), starts.end()});
      }
      for (int i = 0; i < spans.size(); i++) {
        int end = i + 1 < spans.size() ? spans.get(i + 1)[0] : text.length();
        String block = text.substring(spans.get(i)[0], end);
        tasks.add(read(block));
      }
    }
  }

  Optional<String> taskOf(String set, String type) {
    return tasks.stream()
        .filter(task -> task.set().equals(set))
        .filter(task -> task.name().endsWith("Eval") && task.filters().contains(type))
        .map(Task::name)
        .findFirst();
  }

  Optional<String> namedTaskOf(String set) {
    return tasks.stream()
        .filter(task -> task.set().equals(set) && task.byName())
        .map(Task::name)
        .findFirst();
  }

  List<Crossing> crossing(String path) {
    return tasks.stream()
        .filter(Task::byName)
        .flatMap(task ->
            task.crossed().entrySet().stream()
                .filter(crossed -> path.startsWith(prefixOf(crossed.getKey())))
                .map(crossed -> new Crossing(task.set(), crossed.getValue())))
        .toList();
  }

  private String prefixOf(String relativeToBackend) {
    return Path.of(layout.inBackend(relativeToBackend)).normalize() + "/";
  }

  private static Task read(String block) {
    Matcher name = TASK.matcher(block);
    name.find();
    Matcher set = CLASSES.matcher(block);
    return new Task(
        name.group(1),
        set.find() ? set.group(1) : "",
        FILTER.matcher(block).results().map(found -> found.group(1)).toList(),
        BY_NAME.matcher(block).find(),
        crossed(block));
  }

  private static Map<String, String> crossed(String block) {
    Map<String, String> crossed = new LinkedHashMap<>();
    CROSSING
        .matcher(block)
        .results()
        .forEach(list ->
            CROSSED
                .matcher(list.group(1))
                .results()
                .forEach(entry -> crossed.put(entry.group(1), entry.group(2))));
    return crossed;
  }

  record Crossing(String set, String suffix) {}

  private record Task(
      String name,
      String set,
      List<String> filters,
      boolean byName,
      Map<String, String> crossed) {}
}
