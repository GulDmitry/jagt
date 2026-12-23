package technical.maintainability.testability;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ScenarioTagsFitnessTest {

  @Test
  @Tag("scenario:spec-changes/a-marker-names-no-scenario")
  void namesMarkerOfScenarioNoSpecHolds() {
    List<ScenarioMarkers> markers =
        List.of(
            new ScenarioMarkers("cap/one", "A.java"), new ScenarioMarkers("cap/gone", "B.java"));

    assertThat(ScenarioTagsFitness.naming(Set.of("cap/one"), markers))
        .containsExactly("cap/gone in B.java");
  }

  @Test
  void passesMarkersOfScenariosSpecsHold() {
    List<ScenarioMarkers> markers = List.of(new ScenarioMarkers("cap/one", "A.java"));

    assertThat(ScenarioTagsFitness.naming(Set.of("cap/one", "cap/two"), markers)).isEmpty();
  }
}
