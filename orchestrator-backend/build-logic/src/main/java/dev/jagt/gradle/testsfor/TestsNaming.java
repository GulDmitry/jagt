package dev.jagt.gradle.testsfor;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Stream;

final class TestsNaming {

  private final Repo repo;
  private final Layout layout;
  private final SourceSets sourceSets;
  private final Map<String, List<String>> named = new HashMap<>();

  TestsNaming(Repo repo, Layout layout, SourceSets sourceSets) {
    this.repo = repo;
    this.layout = layout;
    this.sourceSets = sourceSets;
  }

  List<String> of(String module, String typeRegex) {
    return named.computeIfAbsent(
        module + ":" + typeRegex, _ -> find(directories(module, this::testsOf), typeRegex));
  }

  List<String> beyond(String path) {
    return layout
        .locate(path)
        .filter(at -> at.set().equals("main") && repo.exists(path))
        .map(
            at ->
                find(
                    directories(at.module(), this::setsBeyondTests),
                    Path.of(path).getFileName().toString().replaceFirst("\\.java$", "")))
        .orElse(List.of());
  }

  List<String> crossing(String path, TestTasks.Crossing crossing) {
    return layout
        .locate(path)
        .map(at -> repo.filesIn(directories(at.module(), unit -> javaOf(unit, crossing.set()))))
        .map(files ->
            files.stream().filter(file -> file.endsWith(crossing.suffix() + ".java")).toList())
        .orElse(List.of());
  }

  private Stream<String> javaOf(String unit, String set) {
    return Stream.of(layout.setDirectory(new Layout.Located(unit, set)) + "/java");
  }

  private Stream<String> testsOf(String unit) {
    return Stream.of(layout.testDirectory(unit));
  }

  private Stream<String> setsBeyondTests(String unit) {
    return sourceSets.beyondMainAndTest(unit).stream()
        .map(set -> layout.setDirectory(new Layout.Located(unit, set)) + "/java");
  }

  private List<String> directories(String module, Function<String, Stream<String>> of) {
    return Stream.concat(Stream.of(module), layout.dependents(module).stream())
        .flatMap(of)
        .toList();
  }

  boolean isProperty(String file) {
    return layout.locate(file).filter(at -> layout.hasPropertyTask(at.module())).isPresent()
        && repo.holds(file, text -> text.contains("import net.jqwik."));
  }

  private List<String> find(List<String> directories, String typeRegex) {
    Pattern fileName = Pattern.compile("/" + typeRegex + "[A-Za-z0-9]*\\.java$");
    TreeSet<String> found = new TreeSet<>();
    repo.filesIn(directories).stream()
        .filter(file -> fileName.matcher(file).find())
        .filter(this::isSuite)
        .forEach(found::add);
    repo.filesWithWord(typeRegex, directories).stream()
        .filter(this::isSuite)
        .forEach(found::add);
    return List.copyOf(found);
  }

  private boolean isSuite(String file) {
    return file.endsWith("Test.java") || isProperty(file);
  }
}
