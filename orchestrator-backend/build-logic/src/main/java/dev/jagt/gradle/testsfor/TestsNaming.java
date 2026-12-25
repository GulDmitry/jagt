package dev.jagt.gradle.testsfor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Stream;

final class TestsNaming {

  private final Repo repo;
  private final Layout layout;
  private final Map<String, List<String>> named = new HashMap<>();

  TestsNaming(Repo repo, Layout layout) {
    this.repo = repo;
    this.layout = layout;
  }

  List<String> of(String module, String typeRegex) {
    return named.computeIfAbsent(module + ":" + typeRegex, _ -> find(module, typeRegex));
  }

  boolean isProperty(String file) {
    return layout.locate(file).filter(at -> layout.hasPropertyTask(at.module())).isPresent()
        && repo.holds(file, text -> text.contains("import net.jqwik."));
  }

  private List<String> find(String module, String typeRegex) {
    List<String> directories =
        Stream.concat(Stream.of(module), layout.dependents(module).stream())
            .map(layout::testDirectory)
            .toList();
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
