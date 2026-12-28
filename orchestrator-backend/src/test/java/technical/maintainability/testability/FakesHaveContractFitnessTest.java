package technical.maintainability.testability;

import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import org.junit.jupiter.api.Test;
import technical.maintainability.testability.FakeShelves.FakeCrate;
import technical.maintainability.testability.FakeShelves.FakeLoose;
import technical.maintainability.testability.FakeShelves.FakeShelf;
import technical.maintainability.testability.FakeShelves.ShelfRun;

class FakesHaveContractFitnessTest {

  private static final String SHELF_PORTS = "technical.maintainability.testability";

  @Test
  void countsOnlyTheFakeNoContractRunUses() {
    var classes =
        new ClassFileImporter().importClasses(FakeShelf.class, FakeCrate.class, ShelfRun.class);

    assertThat(FakesHaveContractFitness.uncovered(classes, SHELF_PORTS))
        .containsExactly(FakeCrate.class.getName());
  }

  @Test
  void skipsFakeThatImplementsNoInterface() {
    var classes = new ClassFileImporter().importClasses(FakeLoose.class);

    assertThat(FakesHaveContractFitness.uncovered(classes, SHELF_PORTS)).isEmpty();
  }

  @Test
  void skipsFakeWhoseInterfaceIsNoPort() {
    var classes = new ClassFileImporter().importClasses(FakeCrate.class);

    assertThat(FakesHaveContractFitness.uncovered(classes, "dev.jagt.orchestrator.port")).isEmpty();
  }
}
