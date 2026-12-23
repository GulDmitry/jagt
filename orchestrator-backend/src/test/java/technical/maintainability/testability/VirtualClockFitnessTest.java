package technical.maintainability.testability;

import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import org.junit.jupiter.api.Test;
import technical.maintainability.testability.VirtualClockShelves.FixedWiring;
import technical.maintainability.testability.VirtualClockShelves.OwnClock;
import technical.maintainability.testability.VirtualClockShelves.VirtualWiring;

class VirtualClockFitnessTest {

  @Test
  void countsTheClassThatBuildsFixedClockAndTheOneThatSubclassesClock() {
    var classes =
        new ClassFileImporter()
            .importClasses(FixedWiring.class, OwnClock.class, VirtualWiring.class);

    assertThat(VirtualClockFitness.otherClocks(classes))
        .containsExactly(FixedWiring.class.getName(), OwnClock.class.getName());
  }
}
