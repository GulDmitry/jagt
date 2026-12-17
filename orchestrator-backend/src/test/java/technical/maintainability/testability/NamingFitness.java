package technical.maintainability.testability;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;

import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.library.freeze.FreezingArchRule;
import dev.jagt.orchestrator.ArchItems;
import dev.jagt.orchestrator.SourceRoots;
import dev.jagt.orchestrator.SuiteKinds;
import fitness.core.Fitness;
import fitness.core.FitnessFunction;
import fitness.core.Measurement;
import fitness.core.Project;

public final class NamingFitness implements Fitness {

  public static ArchRule rule() {
    return classes()
        .that(SuiteKinds.moduleUnitTests())
        .should(SuiteKinds.beNamedAfterMainClassOfItsPackage());
  }

  @Override
  public Measurement measure(FitnessFunction function, Project project) {
    return ArchItems.of(FreezingArchRule.freeze(rule()), SourceRoots.ALL);
  }
}
