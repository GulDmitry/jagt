package fitness.gradle.bind;

import fitness.core.FitnessFunction;
import fitness.gradle.FitnessExtension;
import fitness.gradle.bind.MergedReport.Merged;
import fitness.gradle.check.ContextsCheck;
import fitness.gradle.check.CoverageCheck;
import fitness.gradle.check.ItemsCheck;
import fitness.gradle.check.ReachCheck;
import org.gradle.api.GradleException;
import org.gradle.api.Project;
import org.gradle.api.Task;
import org.gradle.api.tasks.TaskProvider;
import org.gradle.api.tasks.testing.Test;

/**
 * Registers the task that measures a function at the end of a run and puts it after the task it
 * judges.
 */
final class Checks {

  private static final String WHOLE_BUILD_TEST = MergedReport.WHOLE_BUILD_TEST;

  private Checks() {}

  static TaskProvider<ItemsCheck> warnings(Project root, FitnessFunction function) {
    TaskProvider<ItemsCheck> check =
        CheckRegistration.register(root, ItemsCheck.class, "fitnessWarnings", function);
    check.configure(
        task -> task.getItems().set(root.provider(() -> Settings.warningsNotFailing(root))));
    root.getTasks().named(WHOLE_BUILD_TEST).configure(test -> test.finalizedBy(check));
    return check;
  }

  static TaskProvider<ItemsCheck> unlimited(Project root, FitnessFunction function) {
    TaskProvider<ItemsCheck> check =
        CheckRegistration.register(root, ItemsCheck.class, "fitnessUnlimitedRuns", function);
    check.configure(task ->
        task.getItems().set(root.provider(() -> Settings.runsWithoutLimit(root, function))));
    root.getTasks().named(WHOLE_BUILD_TEST).configure(test -> test.finalizedBy(check));
    return check;
  }

  static void contexts(Project root, FitnessExtension extension, FitnessFunction function) {
    Object suite = function.selectors().get("task");
    if (suite == null || root.getTasks().findByName(suite.toString()) == null) {
      throw new GradleException("fitness: " + function.id() + " names no suite task: " + suite);
    }
    TaskProvider<ContextsCheck> check =
        CheckRegistration.register(root, ContextsCheck.class, suite + "ContextCeiling", function);
    check.configure(task -> {
      task.getReports().set(root.getLayout().getBuildDirectory().dir("test-results/" + suite));
      task.getPattern().set(extension.getContextsPattern());
    });
    root.getTasks()
        .named(suite.toString(), Test.class)
        .configure(test -> {
          test.finalizedBy(check);
          extension.getContextsSystemProperties().get().forEach(test::systemProperty);
        });
  }

  static void reach(Project root, FitnessFunction function) {
    Merged merged = MergedReport.of(root);
    TaskProvider<ReachCheck> check =
        CheckRegistration.register(root, ReachCheck.class, "testReachCheck", function);
    check.configure(task -> {
      followMerged(task, merged);
      task.getReport().set(merged.xml());
      task.getClassDirectories().set(merged.classDirectories());
    });
    root.getTasks().named(WHOLE_BUILD_TEST).configure(test -> test.finalizedBy(check));
  }

  static void coverage(Project root, FitnessFunction function) {
    Merged merged = MergedReport.of(root);
    TaskProvider<CoverageCheck> check =
        CheckRegistration.register(root, CoverageCheck.class, "testCoverageCheck", function);
    check.configure(task -> {
      followMerged(task, merged);
      task.getReport().set(merged.xml());
    });
    root.getTasks().named(WHOLE_BUILD_TEST).configure(test -> test.finalizedBy(check));
  }

  private static void followMerged(Task task, Merged merged) {
    task.dependsOn(merged.report());
    task.onlyIf(MergedReport.SKIP_REASON, merged.wholeBuild());
    task.mustRunAfter(
        merged.modules().stream()
            .map(module -> module.getTasks().named("jacocoTestReport"))
            .toList());
  }
}
