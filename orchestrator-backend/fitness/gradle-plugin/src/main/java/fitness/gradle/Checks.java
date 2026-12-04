package fitness.gradle;

import fitness.core.FitnessFunction;
import fitness.gradle.check.CheckstyleCheck;
import fitness.gradle.check.ContextsCheck;
import fitness.gradle.check.CoverageCheck;
import fitness.gradle.check.FitnessFunctionCheck;
import fitness.gradle.check.ItemsCheck;
import fitness.gradle.check.ReachCheck;
import fitness.gradle.check.RunMeasured;
import fitness.gradle.check.VulnerabilityCheck;
import java.io.File;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.gradle.api.GradleException;
import org.gradle.api.Project;
import org.gradle.api.Task;
import org.gradle.api.plugins.quality.Checkstyle;
import org.gradle.api.provider.Provider;
import org.gradle.api.provider.SetProperty;
import org.gradle.api.tasks.TaskCollection;
import org.gradle.api.tasks.TaskProvider;
import org.gradle.api.tasks.testing.Test;
import org.gradle.testing.jacoco.tasks.JacocoReport;

/** Registers the task that measures a function at the end of a run and puts it after the task it judges. */
final class Checks {

  private static final String WHOLE_BUILD_TEST = "test";
  private static final String MERGED_REPORT = "testReachReport";

  private Checks() {}

  static TaskProvider<ItemsCheck> warnings(Project root, FitnessFunction function) {
    TaskProvider<ItemsCheck> check = register(root, ItemsCheck.class, "fitnessWarnings", function);
    check.configure(task -> task.getItems().set(root.provider(() -> Settings.warningsNotFailing(root))));
    root.getTasks().named(WHOLE_BUILD_TEST).configure(test -> test.finalizedBy(check));
    return check;
  }

  static TaskProvider<ItemsCheck> unlimited(Project root, FitnessFunction function) {
    TaskProvider<ItemsCheck> check = register(root, ItemsCheck.class, "fitnessUnlimitedRuns", function);
    check.configure(task -> task.getItems().set(root.provider(() -> Settings.runsWithoutLimit(root, function))));
    root.getTasks().named(WHOLE_BUILD_TEST).configure(test -> test.finalizedBy(check));
    return check;
  }

  static void contexts(Project root, FitnessExtension extension, FitnessFunction function) {
    Object suite = function.selectors().get("task");
    if (suite == null || root.getTasks().findByName(suite.toString()) == null) {
      throw new GradleException("fitness: " + function.id() + " names no suite task: " + suite);
    }
    TaskProvider<ContextsCheck> check =
        register(root, ContextsCheck.class, suite + "ContextCeiling", function);
    check.configure(
        task -> {
          task.getReports().set(root.getLayout().getBuildDirectory().dir("test-results/" + suite));
          task.getPattern().set(extension.getContextsPattern());
        });
    root.getTasks()
        .named(suite.toString(), Test.class)
        .configure(
            test -> {
              test.finalizedBy(check);
              extension.getContextsSystemProperties().get().forEach(test::systemProperty);
            });
  }

  static void reach(Project root, FitnessFunction function) {
    Merged merged = merged(root);
    TaskProvider<ReachCheck> check = register(root, ReachCheck.class, "testReachCheck", function);
    check.configure(
        task -> {
          task.dependsOn(merged.report());
          task.onlyIf(merged.wholeBuild());
          task.getReport().set(merged.xml());
          task.getClassDirectories().set(merged.classDirectories());
          task.mustRunAfter(merged.modules().stream().map(module -> module.getTasks().named("jacocoTestReport")).toList());
        });
    root.getTasks().named(WHOLE_BUILD_TEST).configure(test -> test.finalizedBy(check));
  }

  static void coverage(Project root, FitnessFunction function) {
    Merged merged = merged(root);
    TaskProvider<CoverageCheck> check = register(root, CoverageCheck.class, "testCoverageCheck", function);
    check.configure(
        task -> {
          task.dependsOn(merged.report());
          task.onlyIf(merged.wholeBuild());
          task.getReport().set(merged.xml());
          task.mustRunAfter(merged.modules().stream().map(module -> module.getTasks().named("jacocoTestReport")).toList());
        });
    root.getTasks().named(WHOLE_BUILD_TEST).configure(test -> test.finalizedBy(check));
  }

  private record Merged(
      TaskProvider<JacocoReport> report,
      org.gradle.api.file.RegularFile xml,
      org.gradle.api.specs.Spec<Task> wholeBuild,
      List<Project> modules,
      Provider<Map<String, String>> classDirectories) {}

  /** The one report merging the modules whose test task is in this build's graph, registered by the first row that needs it. */
  private static Merged merged(Project root) {
    List<Project> modules = List.copyOf(root.getAllprojects());
    boolean filtered = root.getGradle().getStartParameter().getTaskNames().contains("--tests");
    Map<String, File> executions = new LinkedHashMap<>();
    Map<String, String> allClasses = new LinkedHashMap<>();
    modules.forEach(
        module -> {
          executions.put(module.getPath(), execution(module));
          allClasses.put(
              module.getPath(),
              module.getLayout().getBuildDirectory().dir("classes/java/main").get().getAsFile().getPath());
        });
    SetProperty<String> ran = root.getObjects().setProperty(String.class);
    root.getGradle()
        .getTaskGraph()
        .whenReady(
            graph ->
                ran.set(
                    modules.stream()
                        .filter(module -> graph.hasTask(testPath(module)))
                        .map(Project::getPath)
                        .toList()));
    Provider<Map<String, String>> classDirectories =
        ran.map(
            reached -> {
              Map<String, String> directories = new LinkedHashMap<>(allClasses);
              directories.keySet().retainAll(reached);
              return directories;
            });
    org.gradle.api.specs.Spec<Task> wholeBuild =
        task ->
            !filtered
                && !ran.get().isEmpty()
                && ran.get().stream().allMatch(path -> executions.get(path).exists());
    var xml = root.getLayout().getBuildDirectory().file("reports/test-reach/reach.xml").get();
    if (root.getTasks().getNames().contains(MERGED_REPORT)) {
      return new Merged(root.getTasks().named(MERGED_REPORT, JacocoReport.class), xml, wholeBuild, modules, classDirectories);
    }
    TaskProvider<JacocoReport> report =
        root.getTasks()
            .register(
                MERGED_REPORT,
                JacocoReport.class,
                task -> {
                  task.getExecutionData().from(ran.map(reached -> reached.stream().map(executions::get).toList()));
                  task.getClassDirectories().from(classDirectories.map(Map::values));
                  task.getSourceDirectories()
                      .from(
                          modules.stream()
                              .map(module -> module.getLayout().getProjectDirectory().dir("src/main/java"))
                              .toList());
                  task.getReports().getXml().getRequired().set(true);
                  task.getReports().getHtml().getRequired().set(false);
                  task.getReports().getXml().getOutputLocation().set(xml);
                  task.onlyIf(wholeBuild);
                  task.mustRunAfter(modules.stream().map(module -> module.getTasks().named(WHOLE_BUILD_TEST)).toList());
                });
    return new Merged(report, xml, wholeBuild, modules, classDirectories);
  }

  private static String testPath(Project module) {
    return module.getPath().equals(":") ? ":" + WHOLE_BUILD_TEST : module.getPath() + ":" + WHOLE_BUILD_TEST;
  }

  private static File execution(Project module) {
    return module.getLayout().getBuildDirectory().file("jacoco/test.exec").get().getAsFile();
  }

  static TaskProvider<VulnerabilityCheck> vulnerabilities(Project root, FitnessFunction function) {
    TaskProvider<VulnerabilityCheck> check =
        register(root, VulnerabilityCheck.class, "fitnessVulnerabilities", function);
    check.configure(task -> task.getExecutable().set(function.selectors().get("tool").toString()));
    return check;
  }

  /** The warnings the Checkstyle tasks of every module reported, counted after they ran. */
  static TaskProvider<CheckstyleCheck> checkstyle(Project root, FitnessFunction function) {
    TaskProvider<CheckstyleCheck> check =
        register(root, CheckstyleCheck.class, "fitnessCheckstyle", function);
    List<TaskCollection<Checkstyle>> tasks =
        root.getAllprojects().stream().map(project -> project.getTasks().withType(Checkstyle.class)).toList();
    check.configure(
        measure -> {
          measure.dependsOn(tasks);
          measure
              .getReports()
              .from(
                  root.provider(
                      () ->
                          tasks.stream()
                              .flatMap(Collection::stream)
                              .map(task -> task.getReports().getXml().getOutputLocation().get().getAsFile())
                              .toList()));
        });
    return check;
  }

  /** A row whose tool measures it inside the run of a suite: the task names where, for the report. */
  static TaskProvider<RunMeasured> runMeasured(Project root, FitnessFunction function, String measuredBy) {
    TaskProvider<RunMeasured> check =
        register(root, RunMeasured.class, "fitness-" + function.id(), function);
    check.configure(task -> task.getMeasuredBy().set(measuredBy));
    return check;
  }

  private static <T extends FitnessFunctionCheck> TaskProvider<T> register(
      Project root, Class<T> type, String name, FitnessFunction function) {
    return root.getTasks()
        .register(
            name,
            type,
            task -> {
              task.setGroup("verification");
              task.setDescription("Measures function " + function.id() + " against its threshold in fitness.yml.");
              task.getFitnessFunctionId().set(function.id());
              task.getLastValues().set(root.getLayout().getBuildDirectory().dir("fitness/last-values"));
              task.getOptional().set(function.optional());
              task.getDirection().set(function.threshold().direction().name());
              task.getLimit().set(function.threshold().limit());
              task.getGoverns().set(function.governs());
              if (function.selectors().get("ratchet") instanceof Boolean ratchet) {
                task.getRatchet().set(ratchet);
              }
              Object hint = function.selectors().get("hint");
              if (hint != null) {
                task.getHint().set(hint.toString());
              }
            });
  }
}
