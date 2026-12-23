package dev.jagt.orchestrator.flow.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.plan.PartRun;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PartViewTest {

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "ASKING|part p2 (web) asks you",
        "ENDED|part p2 (web) ended",
        "RUNNING|part p2 (web) works",
        "WAITING|part p2 (web) waits for an earlier part"
      })
  void namesTheIdTheRepositoryAndWhatThePartIsDoing(PartRun.State state, String line) {
    assertThat(new PartView("p2", "web", state).line()).isEqualTo(line);
  }
}
