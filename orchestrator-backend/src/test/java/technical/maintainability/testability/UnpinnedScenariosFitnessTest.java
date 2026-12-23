package technical.maintainability.testability;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class UnpinnedScenariosFitnessTest {

  @Test
  @Tag("scenario:spec-changes/a-scenario-no-test-pins")
  void namesEachScenarioNoMarkerNames() {
    List<ScenarioMarkers> markers = List.of(new ScenarioMarkers("cap/one", "A.java"));

    assertThat(UnpinnedScenariosFitness.unpinned(Set.of("cap/one", "cap/two", "a/b"), markers))
        .containsExactly("a/b", "cap/two");
  }

  @Test
  void countsScenarioNamedTwiceOnce() {
    List<ScenarioMarkers> markers =
        List.of(new ScenarioMarkers("cap/one", "A.java"), new ScenarioMarkers("cap/one", "B.js"));

    assertThat(UnpinnedScenariosFitness.unpinned(Set.of("cap/one"), markers)).isEmpty();
  }
}
