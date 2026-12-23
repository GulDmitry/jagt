package fitness.gradle.bind;

import fitness.core.FitnessFunction;
import fitness.gradle.FitnessExtension;
import java.util.List;
import java.util.Map;
import org.gradle.api.GradleException;
import org.gradle.api.Project;
import org.gradle.api.tasks.TaskProvider;

/** Binds the tool row named by its `tool:measure` key to the task that measures it. */
public final class Bindings {

  private static final String TEST = "test";

  private static final Map<String, Binder> BY_KEY =
      Map.of(
          "checkstyle:warnings", Bindings::checkstyle,
          "jacoco:line-coverage-percent", Bindings::coverage,
          "jacoco:unreached-classes-with-branch", Bindings::reach,
          "gradle:minutes", Bindings::minutes,
          "gradle:contexts", Bindings::contexts,
          "gradle:runs-without-time-limit",
              (root, _, function, _) -> Checks.unlimited(root, function),
          "gradle:families-per-class",
              (root, _, function, _) -> ToolChecks.reported(root, function),
          "gradle:warnings-not-failing", (root, _, function, _) -> Checks.warnings(root, function),
          "osv-scanner:known-vulnerabilities",
              (root, _, function, _) -> ToolChecks.vulnerabilities(root, function));

  private Bindings() {}

  public static TaskProvider<?> bind(
      Project root,
      FitnessExtension extension,
      FitnessFunction function,
      String key,
      List<FitnessFunction> minutes) {
    Binder binder = BY_KEY.get(key);
    if (binder == null) {
      throw new GradleException("fitness: no measure for " + function.id() + " (" + key + ")");
    }
    return binder.bind(root, extension, function, minutes);
  }

  private static TaskProvider<?> checkstyle(
      Project root,
      FitnessExtension extension,
      FitnessFunction function,
      List<FitnessFunction> minutes) {
    Limits.checkstyle(root, function);
    return ToolChecks.checkstyle(root, function);
  }

  private static TaskProvider<?> coverage(
      Project root,
      FitnessExtension extension,
      FitnessFunction function,
      List<FitnessFunction> minutes) {
    Limits.coverage(root, function);
    Checks.coverage(root, function);
    return ToolChecks.runMeasured(root, function, TEST);
  }

  private static TaskProvider<?> reach(
      Project root,
      FitnessExtension extension,
      FitnessFunction function,
      List<FitnessFunction> minutes) {
    Checks.reach(root, function);
    return ToolChecks.runMeasured(root, function, TEST);
  }

  private static TaskProvider<?> minutes(
      Project root,
      FitnessExtension extension,
      FitnessFunction function,
      List<FitnessFunction> minutes) {
    minutes.add(function);
    return ToolChecks.runMeasured(root, function, Limits.suites(function));
  }

  private static TaskProvider<?> contexts(
      Project root,
      FitnessExtension extension,
      FitnessFunction function,
      List<FitnessFunction> minutes) {
    Checks.contexts(root, extension, function);
    return ToolChecks.runMeasured(root, function, function.selectors().get("task").toString());
  }

  @FunctionalInterface
  private interface Binder {

    TaskProvider<?> bind(
        Project root,
        FitnessExtension extension,
        FitnessFunction function,
        List<FitnessFunction> minutes);
  }
}
