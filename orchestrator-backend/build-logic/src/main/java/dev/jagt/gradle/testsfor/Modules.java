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

record Modules(List<String> names, Map<String, Set<String>> uses) {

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
    List<String> units = new ArrayList<>(names);
    units.addFirst(Layout.ROOT);
    units.forEach(
            unit -> {
              String file = within + (unit.equals(Layout.ROOT) ? "" : unit + "/") + "build.gradle";
              uses.put(
                  unit,
                  PROJECT
                      .matcher(String.join("\n", repo.linesOf(file)))
                      .results()
                      .map(found -> found.group(1))
                      .collect(Collectors.toSet()));
            });
    return new Modules(names, uses);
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
