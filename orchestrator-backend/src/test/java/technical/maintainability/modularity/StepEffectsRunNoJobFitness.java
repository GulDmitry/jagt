package technical.maintainability.modularity;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import dev.jagt.orchestrator.ArchItems;
import dev.jagt.orchestrator.MainClasses;
import fitness.core.Fitness;
import fitness.core.FitnessFunction;
import fitness.core.Measurement;
import fitness.core.Project;

public final class StepEffectsRunNoJobFitness implements Fitness {

  @Override
  public Measurement measure(FitnessFunction function, Project project) {
    return Measurement.of(
        ArchItems.of(
                noClasses()
                    .that()
                    .areAssignableTo("dev.jagt.orchestrator.job.reconcile.StepEffect")
                    .should()
                    .dependOnClassesThat()
                    .areAssignableTo("dev.jagt.orchestrator.job.TaskJob"),
                MainClasses.CODE)
            .items());
  }
}
