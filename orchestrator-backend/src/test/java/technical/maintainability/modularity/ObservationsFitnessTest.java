package technical.maintainability.modularity;

import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import org.junit.jupiter.api.Test;
import technical.maintainability.modularity.FlawedObservations.Certain;
import technical.maintainability.modularity.FlawedObservations.Counted;
import technical.maintainability.modularity.FlawedObservations.Gone;
import technical.maintainability.modularity.FlawedObservations.Reader;
import technical.maintainability.modularity.FlawedObservations.Textual;
import technical.maintainability.modularity.FlawedObservations.Words;

class ObservationsFitnessTest {

  @Test
  void countsEveryTextComponentOfAnObservation() {
    var classes = new ClassFileImporter().importClasses(Textual.class, Words.class, Gone.class);

    assertThat(ObservationsFitness.failures(classes))
        .containsExactlyInAnyOrder("Words.tip", "Words.head", "Words.jobs", "Words.body");
  }

  @Test
  void countsAnObservationWithNoUnreadVariant() {
    var classes = new ClassFileImporter().importClasses(Certain.class, Counted.class);

    assertThat(ObservationsFitness.failures(classes))
        .containsExactly("Certain has no unread variant");
  }

  @Test
  void countsAnObservationBuiltBesideAnAssistantPort() {
    var classes = new ClassFileImporter().importClasses(Reader.class);

    assertThat(ObservationsFitness.failures(classes))
        .containsExactly("Reader builds an observation beside port.assistant");
  }
}
