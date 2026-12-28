package technical.maintainability.testability;

import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import org.junit.jupiter.api.Test;
import technical.maintainability.testability.FakeShelves.FakeCrate;
import technical.maintainability.testability.FakeShelves.FakeLoose;
import technical.maintainability.testability.FakeShelves.FakeShelf;
import technical.maintainability.testability.FakeShelves.ShelfRun;

class FakesHaveContractFitnessTest {

  @Test
  void countsOnlyTheFakeNoContractRunUses() {
    var classes =
        new ClassFileImporter().importClasses(FakeShelf.class, FakeCrate.class, ShelfRun.class);

    assertThat(FakesHaveContractFitness.uncovered(classes))
        .containsExactly(FakeCrate.class.getName());
  }

  @Test
  void skipsFakeThatImplementsNoInterface() {
    var classes = new ClassFileImporter().importClasses(FakeLoose.class);

    assertThat(FakesHaveContractFitness.uncovered(classes)).isEmpty();
  }
}
