package dev.jagt.orchestrator.service.round;

import static dev.jagt.orchestrator.job.TestFlowReportsBuilder.flowReports;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Observation.Cause;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class UnreadRoundsTest {

  private final Clock clock = new FakeClock(Instant.ofEpochMilli(100_000_000));

  @TempDir private Path root;

  private StateService state;
  private UnreadRounds unread;

  @BeforeEach
  void wire() {
    state = stateService().withRoot(root).build();
    unread = new UnreadRounds(state, flowReports().claims(state, clock));
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING).build());
  }

  @Test
  void asksNobodyOnTheSecondUnreadReadRunning() {
    unread.unread("ABC-42", "http://mr/1", Cause.FAILED);
    unread.unread("ABC-42", "http://mr/1", Cause.FAILED);

    assertThat(state.task("ABC-42").orElseThrow().standing().report())
        .isNotEqualTo(AgentReport.QUESTION);
    assertThat(state.task("ABC-42").orElseThrow().round().trailOrNone().unread()).hasSize(2);
  }

  @Test
  void asksTheHumanOnceOnTheThirdUnreadReadNamingItsCauseAndFix() {
    unread.unread("ABC-42", "http://mr/1", Cause.UNPARSED);
    unread.unread("ABC-42", "http://mr/1", Cause.UNPARSED);
    unread.unread("ABC-42", "http://mr/1", Cause.UNPARSED);

    assertThat(state.task("ABC-42").orElseThrow().standing().report())
        .isEqualTo(AgentReport.QUESTION);
    assertThat(state.task("ABC-42").orElseThrow().standing().message())
        .contains("http://mr/1", "3 times running", "notesCommand");
  }

  @Test
  void asksAboutTheCauseOfTheThirdRead() {
    unread.unread("ABC-42", "http://mr/1", Cause.FAILED);
    unread.unread("ABC-42", "http://mr/1", Cause.FAILED);
    unread.unread("ABC-42", "http://mr/1", Cause.CAPPED);

    assertThat(state.task("ABC-42").orElseThrow().standing().message())
        .contains("more discussion pages");
  }

  @Test
  void asksToCheckTheNetworkWhereTheHostWasNeverReached() {
    unread.unread("ABC-42", "http://mr/1", Cause.UNREACHED);
    unread.unread("ABC-42", "http://mr/1", Cause.UNREACHED);
    unread.unread("ABC-42", "http://mr/1", Cause.UNREACHED);

    assertThat(state.task("ABC-42").orElseThrow().standing().message())
        .contains("could not reach the host");
  }

  @Test
  void asksOnlyOnceWhileTheReadsStayUnread() {
    unread.unread("ABC-42", "http://mr/1", Cause.FAILED);
    unread.unread("ABC-42", "http://mr/1", Cause.FAILED);
    unread.unread("ABC-42", "http://mr/1", Cause.FAILED);
    unread.unread("ABC-42", "http://mr/1", Cause.CAPPED);

    assertThat(state.task("ABC-42").orElseThrow().standing().message())
        .contains("sign-in")
        .doesNotContain("discussion pages");
  }

  @Test
  void countsAgainFromOneAfterReadableRound() {
    unread.unread("ABC-42", "http://mr/1", Cause.FAILED);
    unread.unread("ABC-42", "http://mr/1", Cause.FAILED);
    unread.readable("ABC-42");
    unread.unread("ABC-42", "http://mr/1", Cause.FAILED);

    assertThat(state.task("ABC-42").orElseThrow().round().trailOrNone().unread()).hasSize(1);
    assertThat(state.task("ABC-42").orElseThrow().standing().report())
        .isNotEqualTo(AgentReport.QUESTION);
  }

  @Test
  void keepsTheQuestionTheAgentAskedWhereTheThirdReadComes() {
    flowReports().claims(state, clock).ask("ABC-42", AgentReport.QUESTION, "which db?");
    unread.unread("ABC-42", "http://mr/1", Cause.FAILED);
    unread.unread("ABC-42", "http://mr/1", Cause.FAILED);
    unread.unread("ABC-42", "http://mr/1", Cause.FAILED);

    assertThat(state.task("ABC-42").orElseThrow().standing().message()).isEqualTo("which db?");
  }
}
