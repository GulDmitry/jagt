package technical.maintainability.testability;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;

import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.library.freeze.FreezingArchRule;
import dev.jagt.orchestrator.ArchItems;
import dev.jagt.orchestrator.BuilderContent;
import dev.jagt.orchestrator.BuilderKinds;
import dev.jagt.orchestrator.SourceRoots;
import fitness.core.Fitness;
import fitness.core.FitnessFunction;
import fitness.core.Measurement;
import fitness.core.Project;

public final class BuilderWiringFitness implements Fitness {

  public static ArchRule rule() {
    return classes()
        .that(BuilderKinds.testBuilders())
        .should(BuilderContent.wireOneComponentAtMost());
  }

  @Override
  public Measurement measure(FitnessFunction function, Project project) {
    return ArchItems.of(FreezingArchRule.freeze(rule()), SourceRoots.ALL);
  }
}
