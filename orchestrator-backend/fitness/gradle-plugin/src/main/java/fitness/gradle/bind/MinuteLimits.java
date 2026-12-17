package fitness.gradle.bind;

import fitness.core.FitnessFunction;
import fitness.gradle.check.Overruns;
import fitness.gradle.tool.LastValues;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import org.gradle.api.Project;
import org.gradle.api.Task;
import org.gradle.api.provider.MapProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.provider.Provider;
import org.gradle.api.tasks.testing.Test;
import org.jspecify.annotations.Nullable;

/** A gate row limits the tasks it names; the suite row limits every other test task. */
public final class MinuteLimits {

  private final Provider<Long> override;
  private final MapProperty<String, String> overruns;
  private final List<FitnessFunction> functions;
  private final @Nullable FitnessFunction suite;

  private MinuteLimits(
      Provider<Long> override,
      MapProperty<String, String> overruns,
      List<FitnessFunction> functions) {
    this.override = override;
    this.overruns = overruns;
    this.functions = functions;
    suite =
        functions.stream()
            .filter(function -> Limits.tasks(function).isEmpty())
            .findFirst()
            .orElse(null);
  }

  public static void apply(
      Project root,
      Property<String> property,
      List<FitnessFunction> functions,
      MapProperty<String, String> overruns) {
    Provider<Long> override =
        property.flatMap(name -> root.getProviders().gradleProperty(name)).map(Long::parseLong);
    MinuteLimits limits = new MinuteLimits(override, overruns, functions);
    root.getAllprojects().forEach(limits::limitTasksOf);
  }

  private void limitTasksOf(Project project) {
    project
        .getTasks()
        .matching(task -> naming(task.getName()).isPresent())
        .configureEach(task -> limit(task, naming(task.getName()).orElseThrow()));
    if (suite != null) {
      project
          .getTasks()
          .withType(Test.class)
          .matching(task -> naming(task.getName()).isEmpty())
          .configureEach(task -> limit(task, suite));
    }
  }

  private Optional<FitnessFunction> naming(String taskName) {
    return functions.stream()
        .filter(function -> Limits.tasks(function).contains(taskName))
        .findFirst();
  }

  private void limit(Task task, FitnessFunction function) {
    Provider<Long> minutes = override.orElse(function.threshold().limit());
    task.getTimeout().set(minutes.map(value -> Duration.ofMinutes(value * Overruns.HANG_FACTOR)));
    overruns.put(task.getPath(), minutes.map(value -> function.id() + "|" + value));
    LastValues lastValues =
        new LastValues(
            task.getProject()
                .getLayout()
                .getBuildDirectory()
                .dir("fitness/last-values")
                .get()
                .getAsFile()
                .toPath());
    AtomicLong started = new AtomicLong();
    task.doFirst(_ -> started.set(System.nanoTime()));
    task.doLast(_ ->
        lastValues.record(
            function.id(),
            (System.nanoTime() - started.get() + Duration.ofMinutes(1).toNanos() - 1)
                / Duration.ofMinutes(1).toNanos()));
  }
}
