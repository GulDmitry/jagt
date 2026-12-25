package dev.jagt.gradle.testsfor;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class TestsFor {

  private static final List<String> OTHER_SETS =
      List.of(
          "LinuxTest",
          "InstallTest",
          "BoardTest",
          "E2e",
          "EvalSupport",
          "PromptEval",
          "MasterEval",
          "TriageEval",
          "AcceptanceEval");
  private static final String FITNESS_TEST = "root:FitnessTest";
  private static final int WHOLE_SUITE_SECONDS = 2700;
  private static final String PITEST = " -x pitestDiff";

  private final Repo repo;
  private final Layout layout;

  TestsFor(Repo repo, Layout layout) {
    this.repo = repo;
    this.layout = layout;
  }

  public static TestsFor in(Path directory) {
    try {
      Repo repo = Repo.around(directory);
      Path inside = repo.top().toRealPath().relativize(directory.toRealPath());
      return new TestsFor(repo, new Layout(inside.toString().replace('\\', '/')));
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
    Classifier classifier = new Classifier(repo, layout, selection);
    paths.forEach(classifier::take);
    List<String> lines = new ArrayList<>();
    String compile = compile(selection);
    String check = check(selection);
    addGradle(lines, 600, compile);
    addGradle(lines, 600, check);
    boolean wholeSuite = paths.stream().anyMatch(BuildFiles::is);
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
    List<String> dropped = new ArrayList<>();
    List<String> ruleEntries = ruleEntries(selection, dropped);
    if (!wholeSuite && !ruleEntries.isEmpty()) {
      addGradle(lines, 900, testsLine(ruleEntries, "test", Set.of()) + PITEST);
    }
    outermost(selection.fitnessBlocks())
        .forEach(block -> addGradle(lines, 600, "fitness -Pfitness.block=" + block));
    if (selection.needs(Selection.Need.FITNESS)) {
      lines.add("cd " + layout.directory() + "/fitness && timeout 600 ../gradlew test");
    }
    if (selection.needs(Selection.Need.BUILD_LOGIC)) {
      lines.add("cd " + layout.directory() + "/build-logic && timeout 600 ../gradlew test");
    }
    selection.roleEvals().forEach(role -> addGradle(lines, 1800, "roleEval -Prole=" + role));
    selection.shellTests().forEach(file -> lines.add("timeout 600 bats " + file));
    if (selection.needs(Selection.Need.DOCS_EVAL)) {
      addGradle(lines, 1800, "docsEval");
    }
    if (selection.needs(Selection.Need.BOARD)) {
      lines.add("cd board && timeout 600 sh -c 'npm run lint && npm test'");
      addGradle(lines, 900, "boardTest");
    }
    return new Plan(lines, dropped, reads(paths));
  }

  private List<String> reads(List<String> paths) {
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
              + " && timeout "
              + seconds
              + " ./gradlew "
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
    if (selection.needs(Selection.Need.REMOVED_MAIN)) {
      for (String module : Layout.EVERY_UNIT) {
        tasks.add(layout.prefix(module) + ":compileJava");
        tasks.add(layout.prefix(module) + ":compileTestJava");
      }
      OTHER_SETS.forEach(set -> tasks.add(":compile" + set + "Java"));
      tasks.add(":stand:compileStandJava");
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
    return Stream.concat(Stream.of(Layout.ROOT), Layout.MODULES.stream())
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

  private List<String> ruleEntries(Selection selection, List<String> dropped) {
    List<String> entries = new ArrayList<>();
    String tests = layout.testDirectory(Layout.ROOT);
    List<String> tracked = repo.trackedFiles(tests);
    for (String rule : selection.rules()) {
      if (selection.tests().contains("root:" + rule + "Test")) {
        continue;
      }
      Pattern named = Pattern.compile("^" + Pattern.quote(tests) + "/.+/" + rule + "\\.java$");
      if (tracked.stream().anyMatch(file -> named.matcher(file).matches())) {
        if (!entries.contains(FITNESS_TEST)) {
          entries.add(FITNESS_TEST);
        }
      } else if (repo.tracked(tests + "/dev/jagt/orchestrator/" + rule + "Test.java")) {
        entries.add("root:" + rule + "Test");
      } else {
        dropped.add("tests-for: no rule test " + rule + "Test, dropped");
      }
    }
    if (selection.needs(Selection.Need.BOARD)) {
      entries.add("surface:BoardAssetsTest");
      entries.add(FITNESS_TEST);
    }
    return entries;
  }

  public record Plan(List<String> lines, List<String> dropped, List<String> reads) {}
}
