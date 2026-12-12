package fitness.gradle.bind;

import fitness.core.FitnessFunction;
import fitness.gradle.check.FitnessFunctionCheck;
import org.gradle.api.Project;
import org.gradle.api.tasks.TaskProvider;

/** The registration every check shares: its group, description and the values of its row. */
final class CheckRegistration {

  private CheckRegistration() {}

  static <T extends FitnessFunctionCheck> TaskProvider<T> register(
      Project root, Class<T> type, String name, FitnessFunction function) {
    return root.getTasks().register(name, type, task -> describe(task, root, function));
  }

  private static void describe(FitnessFunctionCheck task, Project root, FitnessFunction function) {
    task.setGroup("verification");
    task.setDescription(
        "Measures function " + function.id() + " against its threshold in fitness.yml.");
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
  }
}
