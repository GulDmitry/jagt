package fitness.gradle;

import fitness.core.FitnessFunction;
import fitness.core.run.Block;
import fitness.gradle.bind.Limits;
import fitness.gradle.check.Overruns;
import fitness.gradle.check.RequirementsCheck;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.gradle.api.Project;
import org.gradle.api.tasks.JavaExec;
import org.gradle.api.tasks.SourceSetContainer;
import org.gradle.api.tasks.TaskProvider;

/** Registers the `fitness` task and the task running the engine and project functions. */
final class FitnessTasks {

  private FitnessTasks() {}

  static void register(
      Project root,
      FitnessExtension extension,
      Block block,
      List<Object> measured,
      List<FitnessFunction> minutes,
      TaskProvider<RequirementsCheck> requirements) {
    TaskProvider<JavaExec> functions =
        root.getTasks()
            .register(
                "fitnessFitnessFunctions",
                JavaExec.class,
                task -> configureRun(task, root, extension, block, minutes, requirements));
    root.getTasks()
        .register(
            "fitness",
            task -> {
              task.setGroup("verification");
              task.setDescription(
                  "Runs every fitness function and nothing else; -Pfitness.block=<part of the "
                      + "tree> runs one block.");
              task.dependsOn(requirements);
              task.dependsOn(functions);
              measured.forEach(task::dependsOn);
            });
  }

  private static void configureRun(
      JavaExec task,
      Project root,
      FitnessExtension extension,
      Block block,
      List<FitnessFunction> minutes,
      TaskProvider<RequirementsCheck> requirements) {
    task.setGroup("verification");
    task.setDescription("Measures every engine and project function of fitness.yml in the block.");
    task.setClasspath(extension.getClasspath());
    task.getMainClass().set("fitness.core.run.FitnessRun");
    task.setWorkingDir(root.getProjectDir());
    task.setMaxHeapSize("2g");
    task.args(extension.getFile().get().getAsFile().getAbsolutePath(), block.path());
    minutes.stream()
        .filter(function -> Limits.tasks(function).isEmpty())
        .findFirst()
        .ifPresent(function -> limitRun(task, extension, function));
    task.dependsOn(requirements);
    task.dependsOn(classesOfEverySourceSet(root));
  }

  private static void limitRun(
      JavaExec task, FitnessExtension extension, FitnessFunction function) {
    task.getTimeout().set(Duration.ofMinutes(function.threshold().limit() * Overruns.HANG_FACTOR));
    extension.getLimits().put(task.getPath(), function.id() + "|" + function.threshold().limit());
  }

  private static List<Object> classesOfEverySourceSet(Project root) {
    List<Object> classes = new ArrayList<>();
    for (Project project : root.getAllprojects()) {
      SourceSetContainer sets = project.getExtensions().findByType(SourceSetContainer.class);
      if (sets != null) {
        sets.forEach(set -> classes.add(project.getTasks().named(set.getClassesTaskName())));
      }
    }
    return classes;
  }
}
