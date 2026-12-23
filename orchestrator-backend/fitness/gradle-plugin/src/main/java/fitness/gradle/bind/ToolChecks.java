package fitness.gradle.bind;

import fitness.core.FitnessFunction;
import fitness.gradle.check.CheckstyleCheck;
import fitness.gradle.check.ItemsCheck;
import fitness.gradle.check.RunMeasured;
import fitness.gradle.check.VulnerabilityCheck;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import org.gradle.api.GradleException;
import org.gradle.api.Project;
import org.gradle.api.plugins.quality.Checkstyle;
import org.gradle.api.tasks.TaskCollection;
import org.gradle.api.tasks.TaskProvider;

/** Registers the checks of the rows a build tool measures. */
final class ToolChecks {

  private ToolChecks() {}

  static TaskProvider<VulnerabilityCheck> vulnerabilities(Project root, FitnessFunction function) {
    TaskProvider<VulnerabilityCheck> check =
        CheckRegistration.register(
            root, VulnerabilityCheck.class, "fitnessVulnerabilities", function);
    check.configure(task -> task.getExecutable().set(function.selectors().get("tool").toString()));
    return check;
  }

  /** A row whose items are the lines of the report file one named task writes. */
  static TaskProvider<ItemsCheck> reported(Project root, FitnessFunction function) {
    Object task = function.selectors().get("task");
    Object glob = function.selectors().get("glob");
    if (task == null || glob == null || root.getTasks().findByName(task.toString()) == null) {
      throw new GradleException(
          "fitness: " + function.id() + " names no reporting task and file: " + task + ", " + glob);
    }
    Path report = root.getProjectDir().toPath().resolve(glob.toString());
    TaskProvider<ItemsCheck> check =
        CheckRegistration.register(root, ItemsCheck.class, "fitness-" + function.id(), function);
    check.configure(measure -> {
      measure.dependsOn(task.toString());
      measure.getItems().set(root.provider(() -> lines(report)));
    });
    return check;
  }

  private static List<String> lines(Path report) {
    try {
      return Files.readAllLines(report);
    } catch (IOException e) {
      throw new UncheckedIOException("cannot read " + report, e);
    }
  }

  /** The warnings the Checkstyle tasks of every module reported, counted after they ran. */
  static TaskProvider<CheckstyleCheck> checkstyle(Project root, FitnessFunction function) {
    TaskProvider<CheckstyleCheck> check =
        CheckRegistration.register(root, CheckstyleCheck.class, "fitnessCheckstyle", function);
    List<TaskCollection<Checkstyle>> tasks =
        root.getAllprojects().stream()
            .map(project -> project.getTasks().withType(Checkstyle.class))
            .toList();
    check.configure(measure -> {
      measure.dependsOn(tasks);
      measure.getReports().from(root.provider(() -> xmlReports(tasks)));
    });
    return check;
  }

  private static List<File> xmlReports(List<TaskCollection<Checkstyle>> tasks) {
    return tasks.stream()
        .flatMap(Collection::stream)
        .map(task -> task.getReports().getXml().getOutputLocation().get().getAsFile())
        .toList();
  }

  /**
   * A row whose tool measures it inside the run of a suite: the task names where, for the report.
   */
  static TaskProvider<RunMeasured> runMeasured(
      Project root, FitnessFunction function, String measuredBy) {
    TaskProvider<RunMeasured> check =
        CheckRegistration.register(root, RunMeasured.class, "fitness-" + function.id(), function);
    check.configure(task -> task.getMeasuredBy().set(measuredBy));
    return check;
  }
}
