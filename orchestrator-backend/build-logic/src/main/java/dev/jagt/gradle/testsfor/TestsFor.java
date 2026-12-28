package dev.jagt.gradle.testsfor;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class TestsFor {

  private static final int WHOLE_SUITE_SECONDS = 2700;
  private static final String PITEST = " -x pitestDiff";

  private final Repo repo;
  private final Layout layout;
  private final SourceSets sourceSets;
  private final Index index;
  private final Timeout timeout;

  TestsFor(Repo repo, Layout layout, Timeout timeout) {
    this.repo = repo;
    this.timeout = timeout;
    this.layout = layout;
    this.sourceSets = new SourceSets(repo, layout);
    index = Index.of(repo, layout);
  }

  public static TestsFor in(Path directory, Timeout timeout) {
    try {
      Repo repo = Repo.around(directory);
      Path inside = repo.top().toRealPath().relativize(directory.toRealPath());
      String backend = inside.toString().replace('\\', '/');
      return new TestsFor(repo, new Layout(backend, Modules.of(repo, backend)), timeout);
    } catch (IOException e) {
      throw new UncheckedIOException("cannot resolve the repository around " + directory, e);
    }
  }

  public List<String> changedAgainst(String base) {
    return repo.changed(base);
  }

  public String stripRoot(String path) {
    String prefix = repo.top() + "/";
    return path.startsWith(prefix) ? path.substring(prefix.length()) : path;
  }

  public List<String> resolve(List<String> entries, String base) {
    List<String> paths = entries.stream().map(this::fromRepositoryRoot).toList();
    if (paths.stream().allMatch(repo::exists)) {
      return paths;
    }
    List<String> changed = repo.changed(base);
    paths.stream()
        .filter(path -> !repo.exists(path) && !changed.contains(path))
        .findFirst()
        .ifPresent(
            path -> {
              throw new UnknownPathException(path);
            });
    return paths;
  }

  private String fromRepositoryRoot(String entry) {
    String path = stripRoot(entry);
    return path.startsWith("../")
        ? Path.of(layout.backend()).resolve(path).normalize().toString().replace('\\', '/')
        : path;
  }

  public Plan plan(List<String> paths) {
    Selection selection = new Selection();
    List<String> unreached = new ArrayList<>();
    boolean wholeSuite = false;
    for (String path : paths) {
      Selection one = new Selection();
      Classifier each = new Classifier(repo, layout, one, index);
      each.take(path);
      boolean wholeHere =
          each.isWholeSuite(path) || (!one.runsAnyTest() && each.isNamedInBuildFiles(path));
      wholeSuite |= wholeHere;
      if (!one.runsAnyTest() && !wholeHere) {
        unreached.add(path);
      }
      selection.merge(one);
    }
    return new Plan(render(selection, wholeSuite), unreached, List.copyOf(selection.batch()));
  }

  private List<String> render(Selection selection, boolean wholeSuite) {
    List<String> lines = new ArrayList<>();
    addGradle(lines, 600, compile(selection));
    addGradle(lines, 600, check(selection));
    if (wholeSuite) {
      addGradle(lines, WHOLE_SUITE_SECONDS, "test --rerun-tasks");
    }
    if (!wholeSuite && !(selection.tests().isEmpty() && selection.mainModules().isEmpty())) {
      addGradle(
          lines,
          900,
          testsLine(new ArrayList<>(selection.tests()), "test", selection.mainModules())
              + PITEST);
    }
    if (!wholeSuite && !selection.properties().isEmpty()) {
      addGradle(
          lines,
          900,
          testsLine(new ArrayList<>(selection.properties()), "propertyTest", Set.of()) + PITEST);
    }
    namedTestLines(selection).forEach(line -> addGradle(lines, 900, line));
    outermost(selection.fitnessBlocks())
        .forEach(block -> addGradle(lines, 600, "fitness -Pfitness.block=" + block));
    selection
        .builds()
        .forEach(
            build ->
                lines.add(
                    "cd "
                        + layout.directory()
                        + "/"
                        + build
                        + " && "
                        + timeout.limit(600)
                        + "../gradlew test"));
    selection.roleEvals().forEach(role -> addGradle(lines, 1800, "roleEval -Prole=" + role));
    selection.shellTests().forEach(file -> lines.add(timeout.limit(600) + "bats " + file));
    selection.tasks().forEach(task -> addGradle(lines, task.endsWith("Eval") ? 1800 : 900, task));
    selection
        .npmDirectories()
        .forEach(
            directory ->
                lines.add(
                    "cd "
                        + directory
                        + " && "
                        + timeout.limit(600)
                        + "sh -c 'npm run lint && npm test'"));
    return lines;
  }

  private List<String> namedTestLines(Selection selection) {
    Map<String, List<String>> byTask = new LinkedHashMap<>();
    for (Selection.NamedTest test : selection.namedTests()) {
      byTask
          .computeIfAbsent(layout.prefix(test.module()) + ":" + test.task(), _ -> new ArrayList<>())
          .add(" --tests '*" + test.type() + "'");
    }
    return byTask.entrySet().stream()
        .map(entry -> entry.getKey() + String.join("", entry.getValue()))
        .toList();
  }

  public List<String> reads(List<String> paths) {
    List<String> reads =
        new ArrayList<>(new Pointers(repo.top().resolve(".claude/rules")).readsFor(paths));
    reads.addAll(new Requirements(repo.top().resolve("openspec/specs")).governing(paths));
    return reads;
  }

  private static List<String> outermost(Set<String> blocks) {
    return blocks.stream()
        .filter(
            block -> blocks.stream().noneMatch(other -> block.startsWith(other + ".")))
        .toList();
  }

  private void addGradle(List<String> lines, int seconds, String tasks) {
    if (!tasks.isBlank()) {
      lines.add(
          "cd "
              + layout.directory()
              + " && "
              + timeout.limit(seconds)
              + "./gradlew "
              + tasks.stripLeading());
    }
  }

  private String compile(Selection selection) {
    List<String> tasks = new ArrayList<>();
    for (String module : selection.projects()) {
      tasks.add(layout.prefix(module) + ":compileJava");
      tasks.add(layout.prefix(module) + ":compileTestJava");
    }
    for (String set : selection.otherSets()) {
      tasks.add(layout.prefix(module(set)) + ":compile" + capitalised(set) + "Java");
    }
    if (selection.hasRemovedMain()) {
      for (String module : layout.units()) {
        tasks.add(layout.prefix(module) + ":compileJava");
        tasks.add(layout.prefix(module) + ":compileTestJava");
        for (String set : sourceSets.beyondMainAndTest(module)) {
          tasks.add(layout.prefix(module) + ":compile" + capitalised(module + ":" + set) + "Java");
        }
      }
    }
    return String.join(" ", new LinkedHashSet<>(tasks));
  }

  private String check(Selection selection) {
    List<String> tasks = new ArrayList<>();
    for (String module : selection.projects()) {
      tasks.add(layout.prefix(module) + ":checkstyleMain");
      tasks.add(layout.prefix(module) + ":checkstyleTest");
      tasks.add(layout.prefix(module) + ":pmdMain");
      tasks.add(layout.prefix(module) + ":pmdTest");
    }
    for (String set : selection.otherSets()) {
      tasks.add(layout.prefix(module(set)) + ":checkstyle" + capitalised(set));
      tasks.add(layout.prefix(module(set)) + ":pmd" + capitalised(set));
    }
    return String.join(" ", new LinkedHashSet<>(tasks));
  }

  private static String module(String moduleAndSet) {
    return moduleAndSet.substring(0, moduleAndSet.indexOf(':'));
  }

  private static String capitalised(String moduleAndSet) {
    String set = moduleAndSet.substring(moduleAndSet.indexOf(':') + 1);
    return set.substring(0, 1).toUpperCase(Locale.ROOT) + set.substring(1);
  }

  private String testsLine(List<String> entries, String task, Set<String> whole) {
    return layout.units().stream()
        .map(
            module ->
                whole.contains(module)
                    ? layout.prefix(module) + ":" + task
                    : testsOf(module, entries, task))
        .filter(part -> !part.isEmpty())
        .collect(Collectors.joining(" "));
  }

  private String testsOf(String module, List<String> entries, String task) {
    String names =
        entries.stream()
            .filter(entry -> entry.startsWith(module + ":"))
            .map(entry -> " --tests '*" + entry.substring(module.length() + 1) + "'")
            .collect(Collectors.joining());
    return names.isEmpty() ? "" : layout.prefix(module) + ":" + task + names;
  }

  public record Plan(List<String> lines, List<String> unreached, List<String> batch) {}
}
