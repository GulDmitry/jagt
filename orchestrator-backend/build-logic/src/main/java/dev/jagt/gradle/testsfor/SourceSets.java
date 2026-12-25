package dev.jagt.gradle.testsfor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

final class SourceSets {

  private final Repo repo;
  private final Layout layout;
  private final Map<String, List<String>> cache = new HashMap<>();

  SourceSets(Repo repo, Layout layout) {
    this.repo = repo;
    this.layout = layout;
  }

  List<String> beyondMainAndTest(String unit) {
    return cache.computeIfAbsent(unit, this::list);
  }

  List<String> allTestJava() {
    List<String> files = new ArrayList<>();
    for (String unit : layout.units()) {
      List<String> sets = new ArrayList<>(beyondMainAndTest(unit));
      sets.add("test");
      for (String set : sets) {
        files.addAll(
            repo.filesIn(List.of(layout.setDirectory(new Layout.Located(unit, set)) + "/java"))
                .stream()
                .filter(file -> file.endsWith(".java"))
                .toList());
      }
    }
    return files;
  }

  private List<String> list(String unit) {
    String src = layout.setDirectory(new Layout.Located(unit, ""));
    TreeSet<String> sets = new TreeSet<>();
    for (String file : repo.filesIn(List.of(src))) {
      String[] parts = file.substring(src.length()).split("/");
      if (parts.length > 2 && parts[1].equals("java") && !parts[0].equals("main")
          && !parts[0].equals("test")) {
        sets.add(parts[0]);
      }
    }
    return List.copyOf(sets);
  }
}
