package dev.jagt.gradle.testsfor;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

final class Reaches {

  private static final int HELPER_DEPTH = 2;

  private final Repo repo;
  private final Layout layout;
  private final SourceSets sourceSets;
  private final Map<String, List<String>> byName = new HashMap<>();
  private final List<Entry> entries = new ArrayList<>();
  private final PatternReach patterns = new PatternReach();
  private Set<String> unitDirectories;
  private boolean built;

  Reaches(Repo repo, Layout layout, SourceSets sourceSets) {
    this.repo = repo;
    this.layout = layout;
    this.sourceSets = sourceSets;
  }

  List<String> testsReaching(String path) {
    build();
    Set<String> found = new LinkedHashSet<>();
    found.addAll(byName.getOrDefault(path, List.of()));
    found.addAll(byName.getOrDefault(Path.of(path).getFileName().toString(), List.of()));
    found.addAll(patterns.matching(path));
    for (Entry entry : entries) {
      if (entry.covers(path)) {
        found.add(entry.suite());
      }
    }
    return List.copyOf(found);
  }

  private void build() {
    if (built) {
      return;
    }
    built = true;
    List<String> files = sourceSets.allTestJava();
    unitDirectories =
        layout.units().stream().map(layout::unitDirectory).collect(Collectors.toSet());
    FactReader reader = new FactReader(repo, layout, files);
    Map<String, SuiteFacts> own = new HashMap<>();
    for (String file : files) {
      own.put(file, reader.read(file));
    }
    for (String file : files) {
      if (isSuite(file)) {
        SuiteFacts closed = closure(file, own);
        closed
            .names()
            .forEach(name -> byName.computeIfAbsent(name, _ -> new ArrayList<>()).add(file));
        if (closed.lists()) {
          closed.patterns().forEach(regex -> patterns.add(regex, file));
        }
        closed
            .roots()
            .forEach(root -> entries.add(new Entry(root, file, closed.suffixes(), broad(root))));
      }
    }
  }

  private SuiteFacts closure(String file, Map<String, SuiteFacts> own) {
    SuiteFacts closed = own.get(file);
    Set<String> seen = new HashSet<>(Set.of(file));
    List<String> open = List.of(file);
    for (int depth = 0; depth < HELPER_DEPTH && !open.isEmpty(); depth++) {
      List<String> next = helpersOf(open, own, seen);
      for (String helper : next) {
        closed = closed.merge(own.get(helper)).withName(helper);
      }
      open = next;
    }
    return closed;
  }

  private List<String> helpersOf(
      List<String> files, Map<String, SuiteFacts> own, Set<String> seen) {
    return files.stream()
        .flatMap(file -> own.get(file).references().stream())
        .filter(reference -> !reference.endsWith("Test.java") && seen.add(reference))
        .toList();
  }

  private boolean isSuite(String file) {
    return file.endsWith("Test.java")
        || file.endsWith("Fitness.java")
        || repo.holds(file, text -> text.contains("import net.jqwik."));
  }

  private boolean broad(String root) {
    return root.isEmpty() || root.equals(layout.directory()) || unitDirectories.contains(root);
  }

  private record Entry(String root, String suite, Set<String> suffixes, boolean broad) {

    boolean covers(String path) {
      boolean inside = root.isEmpty() || path.equals(root) || under(path);
      return inside && (!broad || suffixes.stream().anyMatch(path::endsWith));
    }

    private boolean under(String path) {
      return path.length() > root.length()
          && path.charAt(root.length()) == '/'
          && path.startsWith(root);
    }
  }
}
