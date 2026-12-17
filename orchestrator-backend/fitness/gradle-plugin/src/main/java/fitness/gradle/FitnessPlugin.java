package fitness.gradle;

import fitness.core.FitnessConfigException;
import fitness.core.FitnessFunction;
import fitness.core.load.FitnessLoader;
import fitness.core.run.Block;
import fitness.core.run.Requirements;
import fitness.gradle.bind.Bindings;
import fitness.gradle.bind.MinuteLimits;
import fitness.gradle.check.Overruns;
import fitness.gradle.check.RequirementsCheck;
import fitness.gradle.tool.Installed;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.inject.Inject;
import org.gradle.api.GradleException;
import org.gradle.api.Plugin;
import org.gradle.api.Project;
import org.gradle.api.flow.FlowProviders;
import org.gradle.api.flow.FlowScope;
import org.gradle.api.tasks.PathSensitivity;
import org.gradle.api.tasks.TaskProvider;

/**
 * Binds each tool row of fitness.yml to the build: the tool enforces its number, or a check
 * measures it. The `fitness` task runs every function of a block,
 * `-Pfitness.block=<dimension>[.<characteristic>[.<subcharacteristic>]]`.
 */
public final class FitnessPlugin implements Plugin<Project> {

  private static final String BLOCK = "fitness.block";

  private static final Set<String> TIME_MEASURES = Set.of("minutes", "runs-without-time-limit");

  private final FlowScope flow;
  private final FlowProviders providers;

  @Inject
  public FitnessPlugin(FlowScope flow, FlowProviders providers) {
    this.flow = flow;
    this.providers = providers;
  }

  @Override
  public void apply(Project root) {
    FitnessExtension extension = root.getExtensions().create("fitness", FitnessExtension.class);
    extension.getMinutesProperty().convention("fitness.minutes");
    extension.getTimed().convention(true);
    root.getGradle().projectsEvaluated(_ -> wire(root, extension));
  }

  private void wire(Project root, FitnessExtension extension) {
    if (!extension.getFile().isPresent()) {
      throw new GradleException("fitness { file = ... } names no fitness.yml");
    }
    Block block = block(root);
    List<Object> measured = new ArrayList<>();
    List<FitnessFunction> minutes = new ArrayList<>();
    boolean timed = extension.getTimed().get();
    List<FitnessFunction> toolFunctions =
        FitnessLoader.forTools()
            .load(extension.getFile().get().getAsFile().toPath())
            .functions()
            .stream()
            .filter(function ->
                timed
                    || !TIME_MEASURES.contains(
                        function.selectors().getOrDefault("measure", "").toString()))
            .toList();
    TaskProvider<RequirementsCheck> requirements = requirements(root, toolFunctions);
    for (FitnessFunction function : toolFunctions) {
      String tool = function.selectors().getOrDefault("tool", "").toString();
      String measure = function.selectors().getOrDefault("measure", "").toString();
      String key = tool + ":" + measure;
      TaskProvider<?> check = Bindings.bind(root, extension, function, key, minutes);
      if (check != null && block.covers(function.section())) {
        check.configure(task -> task.mustRunAfter(requirements));
        measured.add(check);
      }
    }
    root.getTasks()
        .named("test")
        .configure(test ->
            test.getInputs()
                .files(
                    root.getProviders()
                        .of(
                            TrackedFiles.class,
                            source ->
                                source.getParameters().getDirectory().set(root.getProjectDir())))
                .withPropertyName("trackedFiles")
                .withPathSensitivity(PathSensitivity.RELATIVE));
    overruns(extension);
    MinuteLimits.apply(root, extension.getMinutesProperty(), minutes, extension.getLimits());
    FitnessTasks.register(root, extension, block, measured, minutes, requirements);
  }

  /**
   * The tools the rows name, checked before any function runs; a missing tool of a required row
   * fails the `fitness` task.
   */
  private static TaskProvider<RequirementsCheck> requirements(
      Project root, List<FitnessFunction> toolFunctions) {
    Installed installed = Installed.of(root);
    Map<String, String> missing = new LinkedHashMap<>();
    Requirements.missing(toolFunctions, Map.of(), installed, Set.of()).stream()
        .filter(gap -> !gap.function().optional())
        .forEach(gap -> missing.put(gap.key(), gap.need()));
    return root.getTasks()
        .register(
            "fitnessRequirements",
            RequirementsCheck.class,
            task -> {
              task.setGroup("verification");
              task.setDescription(
                  "Fails when a tool a required row of fitness.yml names is missing.");
              task.getMissing().set(missing);
            });
  }

  private static Block block(Project root) {
    String path = root.getProviders().gradleProperty(BLOCK).getOrElse("");
    try {
      return Block.of(path);
    } catch (FitnessConfigException e) {
      throw new GradleException("-P" + BLOCK + " names no part of the reserved tree: " + path, e);
    }
  }

  private void overruns(FitnessExtension extension) {
    flow.always(
        Overruns.class,
        spec -> {
          spec.getParameters().getResult().set(providers.getBuildWorkResult());
          spec.getParameters().getLimits().set(extension.getLimits());
        });
  }
}
