package technical.maintainability.testability;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ScenarioMarkersTest {

  @Test
  void readsJunitTagOfScenario() {
    String text = "@Tag(\"scenario:cap/one\")\nclass T {}\n@Tag(\"stand\")\n";

    assertThat(ScenarioMarkers.in("T.java", text))
        .containsExactly(new ScenarioMarkers("cap/one", "T.java"));
  }

  @Test
  void readsLineCommentOfBoardTestBatsFileAndEvalCase() {
    String slash = "  // scenario: cap/one\ntest('x', () => {});\n";
    String hash = "# scenario: cap/two\n";

    assertThat(ScenarioMarkers.in("board/test/a.test.js", slash)).hasSize(1);
    assertThat(ScenarioMarkers.in("scripts/a.bats", hash)).hasSize(1);
    assertThat(ScenarioMarkers.in("roles/x/eval/01.yml", hash)).hasSize(1);
  }

  @Test
  void ignoresMarkerFormOfAnotherKindOfFile() {
    assertThat(ScenarioMarkers.in("docs/a.md", "# scenario: cap/one\n")).isEmpty();
    assertThat(ScenarioMarkers.in("T.java", "// scenario: cap/one\n")).isEmpty();
  }
}
