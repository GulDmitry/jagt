package dev.jagt.gradle.testsfor;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

record Modules(
    List<String> names, Map<String, Set<String>> uses, Set<String> withPropertyTask) {

  private static final String PROPERTY_PLUGIN = "id 'jagt.property-tests'";
  private static final Pattern INCLUDE = Pattern.compile("(?m)^include\\s+'([\\w-]+)'");
  private static final Pattern PROJECT = Pattern.compile("project\\(':([\\w-]+)'\\)");

  static Modules of(Repo repo, String backend) {
    String within = backend.isEmpty() ? "" : backend + "/";
    List<String> names =
        INCLUDE
            .matcher(String.join("\n", repo.linesOf(within + "settings.gradle")))
            .results()
            .map(found -> found.group(1))
            .toList();
    Map<String, Set<String>> uses = new HashMap<>();
    Set<String> withPropertyTask = new HashSet<>();
    List<String> units = new ArrayList<>(names);
    units.addFirst(Layout.ROOT);
    for (String unit : units) {
      String file = within + (unit.equals(Layout.ROOT) ? "" : unit + "/") + "build.gradle";
      String text = String.join("\n", repo.linesOf(file));
      if (text.contains(PROPERTY_PLUGIN)) {
        withPropertyTask.add(unit);
      }
      uses.put(unit, projectsIn(text));
    }
    return new Modules(names, uses, withPropertyTask);
  }

  private static Set<String> projectsIn(String text) {
    return PROJECT
        .matcher(text)
        .results()
        .map(found -> found.group(1))
        .collect(Collectors.toSet());
  }

  List<String> units() {
    List<String> units = new ArrayList<>(names);
    units.addFirst(Layout.ROOT);
    return List.copyOf(units);
  }

  List<String> dependents(String module) {
    Set<String> found = new HashSet<>();
    Deque<String> open = new ArrayDeque<>(List.of(module));
    while (!open.isEmpty()) {
      String used = open.pop();
      for (String unit : units()) {
        if (uses.getOrDefault(unit, Set.of()).contains(used) && found.add(unit)) {
          open.push(unit);
        }
      }
    }
    List<String> ordered = new ArrayList<>(names.stream().filter(found::contains).toList());
    if (found.contains(Layout.ROOT)) {
      ordered.add(Layout.ROOT);
    }
    return ordered;
  }
}
