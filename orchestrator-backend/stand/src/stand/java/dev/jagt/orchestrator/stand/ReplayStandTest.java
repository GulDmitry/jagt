package dev.jagt.orchestrator.stand;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class ReplayStandTest {

  @Test
  void recordedTicketReplaysOntoTheDeployBranchWithinTheFrame() throws Exception {
    Path recording =
        Path.of(ReplayStandTest.class.getResource("/recordings/happy-path.jsonl").toURI());
    try (StandRun stand = StandRun.replay("replay-happy-path", StandMode.ACT, recording)) {

      StandOutcome outcome = stand.drive(Script.to("ABC-1", "DEPLOYED").within(WaitCeiling.LIMIT));

      assertThat(stand.evidence().replayLog().divergences()).as(outcome.describe()).isEmpty();
      assertThat(stand.evidence().replayLog().drained()).as(outcome.describe()).isTrue();
      assertThat(outcome.status()).as(outcome.describe()).isEqualTo("DEPLOYED");
      assertThat(stand.site().project().deployBranch().file("greet.sh"))
          .as(outcome.describe())
          .contains("World");
      assertThat(stand.evidence().violations()).as(outcome.describe()).isEmpty();
      stand.passed();
    }
  }

  @Test
  void deployedTaskPassesAcceptanceWhenTheRecordedFlowRunsAgainstTheStandsApp() throws Exception {
    Path recording =
        Path.of(
            ReplayStandTest.class.getResource("/recordings/happy-path-acceptance.jsonl").toURI());
    try (StandRun stand = StandRun.replay("replay-acceptance-flow", StandMode.ACT, recording)) {

      StandOutcome outcome = stand.drive(Script.to("ABC-1", "DEPLOYED").within(WaitCeiling.LIMIT));

      assertThat(stand.evidence().replayLog().divergences()).as(outcome.describe()).isEmpty();
      assertThat(outcome.status()).as(outcome.describe()).isEqualTo("DEPLOYED");
      assertThat(stand.evidence().roleEnding("ABC-1", "acceptance"))
          .as(outcome.describe())
          .isEqualTo("PASSED");
      assertThat(stand.evidence().acceptanceReport())
          .as(outcome.describe())
          .contains("| @AC-1 | MET |");
      stand.passed();
    }
  }

  @Test
  void endsAsDivergenceNamingTheStepRecordingNeverAnswered() throws Exception {
    Path recording =
        Path.of(
            ReplayStandTest.class.getResource("/recordings/happy-path-skips-ship.jsonl").toURI());
    try (StandRun stand = StandRun.replay("replay-skips-ship", StandMode.ACT, recording)) {

      StandOutcome outcome = stand.drive(Script.to("ABC-1", "DEPLOYED").within(WaitCeiling.LIMIT));

      assertThat(stand.evidence().replayLog().divergences())
          .as(outcome.describe())
          .singleElement()
          .satisfies(divergence -> assertThat(divergence).startsWith("ship: "));
      stand.passed();
    }
  }
}
