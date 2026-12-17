package fitness.gradle.bind;

import fitness.core.FitnessFunction;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import org.gradle.api.Project;
import org.gradle.api.plugins.quality.CheckstyleExtension;
import org.gradle.api.plugins.quality.CheckstylePlugin;
import org.gradle.testing.jacoco.tasks.JacocoCoverageVerification;

/** The rows whose tool enforces the number itself: the build hands the tool the row's threshold. */
public final class Limits {

  private Limits() {}

  public static Set<String> tasks(FitnessFunction function) {
    Object names = function.selectors().get("task");
    return names == null
        ? Set.of()
        : Arrays.stream(names.toString().split(",")).map(String::trim).collect(Collectors.toSet());
  }

  /**
   * The suite tasks a minutes row limits, by name: the gate tasks it names, else every test task.
   */
  static String suites(FitnessFunction function) {
    return tasks(function).isEmpty()
        ? "test"
        : String.join(",", tasks(function).stream().sorted().toList());
  }

  static void checkstyle(Project root, FitnessFunction function) {
    root.getAllprojects()
        .forEach(project ->
            project
                .getPlugins()
                .withType(
                    CheckstylePlugin.class,
                    _ ->
                        project
                            .getExtensions()
                            .getByType(CheckstyleExtension.class)
                            .setMaxWarnings((int) function.threshold().limit())));
  }

  static void coverage(Project root, FitnessFunction function) {
    BigDecimal ratio = BigDecimal.valueOf(function.threshold().limit()).movePointLeft(2);
    root.getAllprojects()
        .forEach(project ->
            project
                .getTasks()
                .withType(JacocoCoverageVerification.class)
                .configureEach(task -> floorLines(task, ratio)));
  }

  private static void floorLines(JacocoCoverageVerification task, BigDecimal ratio) {
    task.getViolationRules()
        .rule(violation ->
            violation.limit(limit -> {
              limit.setCounter("LINE");
              limit.setValue("COVEREDRATIO");
              limit.setMinimum(ratio);
            }));
  }
}
