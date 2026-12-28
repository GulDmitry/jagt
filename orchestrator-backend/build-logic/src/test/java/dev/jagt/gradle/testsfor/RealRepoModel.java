package dev.jagt.gradle.testsfor;

import dev.jagt.gradle.exec.Git;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.PathMatcher;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

final class RealRepoModel {

  private static final Path BACKEND = Path.of("..").toAbsolutePath().normalize();
  private static final Path TOP = BACKEND.getParent();
  private static final Pattern PACKAGE = Pattern.compile("(?m)^package\\s+([\\w.]+);");
  private static final Pattern IMPORT =
      Pattern.compile("(?m)^import\\s+(?:static\\s+)?([\\w.]+?)(?:\\.\\*)?;");
  private static final Pattern MAIN_FILE =
      Pattern.compile("(.*)/src/main/java/.+/(\\w+)\\.java");
  private static final Pattern E2E_FILE =
      Pattern.compile(".*/src/e2e/java/.+/(\\w+Test)\\.java");
  private static final Pattern TEST_SOURCE_FILE =
      Pattern.compile("(.*)/src/(?:test|testFixtures)/java/.+/(\\w+)\\.java");
  private static final Pattern TEST_FILE =
      Pattern.compile("(.*)/src/test/java/.+/(\\w+)\\.java");

  private RealRepoModel() {}

  static List<String> unreachedPaths() {
    List<PathMatcher> exempt =
        exemptions().stream()
            .map(glob -> FileSystems.getDefault().getPathMatcher("glob:" + glob))
            .toList();
    List<String> tracked =
        new Git(TOP)
            .lines("ls-files").stream()
                .filter(file -> Files.isRegularFile(TOP.resolve(file)))
                .filter(file -> exempt.stream().noneMatch(m -> m.matches(Path.of(file))))
                .toList();
    return TestsFor.in(BACKEND, new Timeout("timeout")).plan(tracked).unreached();
  }

  static List<String> testsLeftOutWhenTheClassTheyImportChanges() {
    return testsLeftOutWhenClassChanges(MAIN_FILE, false);
  }

  static List<String> testsLeftOutWhenTestSourceOrSharedTestClassChanges() {
    return testsLeftOutWhenClassChanges(TEST_SOURCE_FILE, true);
  }

  private static List<String> testsLeftOutWhenClassChanges(Pattern changed, boolean selfRuns) {
    List<String> files =
        new Git(TOP).lines("ls-files", "--", "*.java").stream()
            .filter(file -> Files.isRegularFile(TOP.resolve(file)))
            .toList();
    List<Suite> suites = suitesIn(files);
    Map<String, List<Suite>> importing = new HashMap<>();
    Map<String, List<Suite>> samePackage = new HashMap<>();
    for (Suite suite : suites) {
      IMPORT
          .matcher(suite.text())
          .results()
          .forEach(
              found ->
                  importing.computeIfAbsent(found.group(1), _ -> new ArrayList<>()).add(suite));
      samePackage.computeIfAbsent(packageOf(suite.text()), _ -> new ArrayList<>()).add(suite);
    }
    TestsFor testsFor = TestsFor.in(BACKEND, new Timeout("timeout"));
    List<String> left = new ArrayList<>();
    for (String file : files) {
      Matcher main = changed.matcher(file);
      if (main.matches()) {
        Set<Suite> users = usersOf(file, main.group(2), importing, samePackage);
        if (selfRuns) {
          suites.stream().filter(suite -> suite.file().equals(file)).forEach(users::add);
        }
        List<String> lines = testsFor.plan(List.of(file)).lines();
        users.stream()
            .filter(suite -> !runs(lines, suite))
            .forEach(suite -> left.add(file + " leaves out " + suite.file()));
      }
    }
    return left;
  }

  static List<String> rootRuleTestsLeftOutWhenOneMainClassUnderEachPathLiteralChanges() {
    List<String> files = trackedJava();
    String rootTests = BACKEND.getFileName() + "/src/test/java/";
    List<Suite> rootSuites =
        suitesIn(files).stream().filter(suite -> suite.unit().equals(Layout.ROOT)).toList();
    TestsFor testsFor = TestsFor.in(BACKEND, new Timeout("timeout"));
    List<String> left = new ArrayList<>();
    for (String holder : files) {
      if (holder.startsWith(rootTests)) {
        String text = read(TOP.resolve(holder));
        List<Suite> readers = readersOf(holder, text, rootSuites);
        for (String literal : mainPathLiterals(text)) {
          String changed = firstMainClassUnder(BACKEND.getFileName() + "/" + literal, files);
          if (changed != null) {
            List<String> lines = testsFor.plan(List.of(changed)).lines();
            readers.stream()
                .filter(suite -> !runs(lines, suite) && !runsEveryTest(lines))
                .forEach(suite -> left.add(changed + " leaves out " + suite.file()));
          }
        }
      }
    }
    return left;
  }

  static List<String> e2eSuitesLeftOutWhenOneMainClassPerPackageTheyNameChanges() {
    List<String> files = trackedJava();
    Map<String, List<String>> mainByType = new HashMap<>();
    for (String file : files) {
      Matcher main = MAIN_FILE.matcher(file);
      if (main.matches()) {
        mainByType.computeIfAbsent(main.group(2), _ -> new ArrayList<>()).add(file);
      }
    }
    TestsFor testsFor = TestsFor.in(BACKEND, new Timeout("timeout"));
    List<String> left = new ArrayList<>();
    Map<String, List<String>> plans = new HashMap<>();
    for (String suite : files) {
      Matcher flow = E2E_FILE.matcher(suite);
      if (flow.matches()) {
        Set<String> packages = new HashSet<>();
        wordsOf(read(TOP.resolve(suite))).stream()
            .flatMap(word -> mainByType.getOrDefault(word, List.of()).stream())
            .filter(file -> packages.add(packageOf(read(TOP.resolve(file)))))
            .filter(
                file ->
                    !taskRuns(
                        plans.computeIfAbsent(
                            file, changed -> testsFor.plan(List.of(changed)).lines()),
                        "",
                        "e2eTest",
                        flow.group(1)))
            .forEach(file -> left.add(file + " leaves out " + suite));
      }
    }
    return left;
  }

  private static List<String> trackedJava() {
    return new Git(TOP).lines("ls-files", "--", "*.java").stream()
        .filter(file -> Files.isRegularFile(TOP.resolve(file)))
        .toList();
  }

  private static List<Suite> readersOf(String holder, String text, List<Suite> rootSuites) {
    Pattern holderType =
        Pattern.compile("\\b" + holder.replaceAll(".*/(\\w+)\\.java", "$1") + "\\b");
    return rootSuites.stream()
        .filter(
            suite ->
                suite.file().equals(holder)
                    || (packageOf(suite.text()).equals(packageOf(text))
                        && holderType.matcher(suite.text()).find()))
        .toList();
  }

  private static List<String> mainPathLiterals(String text) {
    return Pattern.compile("\"(\\w+(?:-\\w+)*/src/main/[\\w/.]*)\"")
        .matcher(text)
        .results()
        .map(found -> found.group(1))
        .distinct()
        .toList();
  }

  private static String firstMainClassUnder(String path, List<String> files) {
    return files.stream()
        .filter(file -> file.startsWith(path) && MAIN_FILE.matcher(file).matches())
        .sorted()
        .findFirst()
        .orElse(null);
  }

  private static Set<String> wordsOf(String text) {
    return Pattern.compile("\\b\\w+\\b")
        .matcher(text)
        .results()
        .map(found -> found.group())
        .collect(Collectors.toCollection(TreeSet::new));
  }

  private static List<Suite> suitesIn(List<String> files) {
    List<Suite> suites = new ArrayList<>();
    for (String file : files) {
      Matcher test = TEST_FILE.matcher(file);
      if (!test.matches()) {
        continue;
      }
      String text = read(TOP.resolve(file));
      String unit = unitOf(test.group(1));
      Path buildFile =
          (unit.equals(Layout.ROOT) ? BACKEND : BACKEND.resolve(unit)).resolve("build.gradle");
      boolean jqwik = text.contains("import net.jqwik.");
      boolean property = jqwik && read(buildFile).contains("id 'jagt.property-tests'");
      if (test.group(2).endsWith("Test") || jqwik) {
        suites.add(new Suite(file, unit, test.group(2), text, property));
      }
    }
    return suites;
  }

  private static Set<Suite> usersOf(
      String file,
      String type,
      Map<String, List<Suite>> importing,
      Map<String, List<Suite>> samePackage) {
    String packageName = packageOf(read(TOP.resolve(file)));
    Set<Suite> users = new HashSet<>(importing.getOrDefault(packageName + "." + type, List.of()));
    Pattern word = Pattern.compile("\\b" + type + "\\b");
    samePackage.getOrDefault(packageName, List.of()).stream()
        .filter(suite -> word.matcher(suite.text()).find())
        .forEach(users::add);
    users.removeIf(suite -> suite.type().equals(type));
    return users;
  }

  private static boolean runs(List<String> lines, Suite suite) {
    if (!suite.unit().equals(Layout.ROOT) && !modules().contains(suite.unit())) {
      return lines.stream()
          .anyMatch(
              line ->
                  line.contains("/" + suite.unit() + " && timeout")
                      || line.contains("test --rerun-tasks"));
    }
    String prefix = suite.unit().equals(Layout.ROOT) ? "" : ":" + suite.unit();
    return taskRuns(lines, prefix, suite.property() ? "propertyTest" : "test", suite.type());
  }

  private static boolean runsEveryTest(List<String> lines) {
    return lines.stream().anyMatch(line -> line.contains("./gradlew test --rerun-tasks"));
  }

  private static boolean taskRuns(List<String> lines, String prefix, String task, String type) {
    Pattern whole =
        Pattern.compile("(?:^|\\s)" + prefix + ":" + task + "(?!\\s+--tests)(?:\\s|$)");
    Pattern named =
        Pattern.compile(
            "(?:^|\\s)" + prefix + ":" + task + "(?:\\s+--tests '[^']*')*\\s+--tests '\\*"
                + type + "'");
    return lines.stream()
        .anyMatch(line -> whole.matcher(line).find() || named.matcher(line).find());
  }

  private static List<String> modules() {
    Pattern include = Pattern.compile("(?m)^include\\s+'([\\w-]+)'");
    return include.matcher(read(BACKEND.resolve("settings.gradle"))).results()
        .map(found -> found.group(1))
        .toList();
  }

  private static String unitOf(String directory) {
    String backend = BACKEND.getFileName() + "/";
    Pattern build = Pattern.compile("(?m)^includeBuild\\s+'([\\w-]+)'");
    String included =
        build
            .matcher(read(BACKEND.resolve("settings.gradle")))
            .results()
            .map(found -> found.group(1))
            .filter(name -> directory.startsWith(backend + name + "/"))
            .findFirst()
            .orElse("");
    if (!included.isEmpty()) {
      return included;
    }
    return directory.equals(BACKEND.getFileName().toString())
        ? Layout.ROOT
        : directory.substring(directory.lastIndexOf('/') + 1);
  }

  private static String packageOf(String text) {
    Matcher found = PACKAGE.matcher(text);
    return found.find() ? found.group(1) : "";
  }

  private static List<String> exemptions() {
    Path file = Path.of("src/test/resources/unreached-paths.txt");
    try {
      return Files.readAllLines(file).stream()
          .filter(line -> !line.isBlank() && !line.startsWith("#"))
          .map(line -> line.split("\\s+#", 2)[0].strip())
          .toList();
    } catch (IOException e) {
      throw new UncheckedIOException("cannot read " + file, e);
    }
  }

  private static String read(Path file) {
    try {
      return Files.readString(file);
    } catch (IOException e) {
      throw new UncheckedIOException("cannot read " + file, e);
    }
  }

  private record Suite(String file, String unit, String type, String text, boolean property) {}
}
