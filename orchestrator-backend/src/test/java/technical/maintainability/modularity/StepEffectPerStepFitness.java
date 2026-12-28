package technical.maintainability.modularity;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaConstructorCall;
import dev.jagt.orchestrator.MainClasses;
import fitness.core.Fitness;
import fitness.core.FitnessFunction;
import fitness.core.Measurement;
import fitness.core.Project;
import java.util.List;

public final class StepEffectPerStepFitness implements Fitness {

  private static final String STEP = "dev.jagt.orchestrator.flow.ProgressStep";
  private static final String EFFECT = "dev.jagt.orchestrator.job.reconcile.StepEffect";

  @Override
  public Measurement measure(FitnessFunction function, Project project) {
    List<JavaClass> effects =
        MainClasses.CODE.stream()
            .filter(type -> type.isAssignableTo(EFFECT) && !type.isInterface())
            .toList();
    return Measurement.of(
        MainClasses.CODE.get(STEP).getAllSubclasses().stream()
            .filter(step -> !step.isInterface())
            .filter(step -> effects.stream().filter(effect -> names(effect, step)).count() != 1)
            .map(step -> "a progress step has not exactly one step effect: " + step.getName())
            .sorted()
            .toList());
  }

  private static boolean names(JavaClass effect, JavaClass step) {
    return effect.getMethod("step").getConstructorCallsFromSelf().stream()
        .map(JavaConstructorCall::getTargetOwner)
        .anyMatch(owner -> owner.equals(step));
  }
}
