package technical.maintainability.testability;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;

import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.library.freeze.FreezingArchRule;
import dev.jagt.orchestrator.ArchItems;
import dev.jagt.orchestrator.MethodRoles;
import dev.jagt.orchestrator.SourceRoots;
import dev.jagt.orchestrator.SuiteKinds;
import fitness.core.Fitness;
import fitness.core.FitnessFunction;
import fitness.core.Measurement;
import fitness.core.Project;

public final class HelperMethodsFitness implements Fitness {

  public static ArchRule rule() {
    return methods()
        .that()
        .areDeclaredInClassesThat(SuiteKinds.declaredInTestClass())
        .should(MethodRoles.beTestSetupOrArguments());
  }

  @Override
  public Measurement measure(FitnessFunction function, Project project) {
    return ArchItems.of(FreezingArchRule.freeze(rule()), SourceRoots.ALL);
  }
}
