package technical.maintainability.testability;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.lang.ArchRule;
import dev.jagt.orchestrator.ArchItems;
import dev.jagt.orchestrator.BuilderContent;
import dev.jagt.orchestrator.BuilderKinds;
import dev.jagt.orchestrator.SourceRoots;
import fitness.core.Fitness;
import fitness.core.FitnessFunction;
import fitness.core.Measurement;
import fitness.core.Project;

public final class BuilderCallsFitness implements Fitness {

  public static ArchRule rule() {
    return noClasses()
        .that(BuilderKinds.testBuilders())
        .should()
        .callMethodWhere(BuilderContent.readClockRandomMockOrAssertion());
  }

  @Override
  public Measurement measure(FitnessFunction function, Project project) {
    return ArchItems.of(rule(), SourceRoots.ALL);
  }
}
