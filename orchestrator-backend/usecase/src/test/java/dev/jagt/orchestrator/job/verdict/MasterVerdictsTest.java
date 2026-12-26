package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.job.verdict.TestMasterVerdictsBuilder.masterVerdicts;
import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.job.master.MasterShip;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.MasterDecisions;
import dev.jagt.orchestrator.service.master.MasterVerdict;
import dev.jagt.orchestrator.service.relay.SessionRelay;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterVerdictsTest {

  @TempDir private Path root;

  private SessionRelay sessions;
  private MasterShip ship;
  private MasterDecisions decisions;
  private ConfigFile.ArbiterConfig acting;
  private MasterVerdict guardInverted;
  private TaskState reviewPending;
  private StateService state;
  private MasterVerdicts verdicts;

  @BeforeEach
  void setUp() throws Exception {
    sessions = mock(SessionRelay.class);
    ship = mock(MasterShip.class);
    TestMasterVerdictsBuilder round = masterVerdicts().withRoot(root);
    decisions = spy(new MasterDecisions(mock()));
    acting = round.acting();
    guardInverted = round.guardInverted(1);
    state = stateService().withRoot(root).build();
    reviewPending = round.reviewPending();
    verdicts = round.verdicts(state, sessions, mock(), ship, decisions, mock());
  }

  @Test
  void sendsRoundThatIsNotReadyBackToWhoeverWroteTheCode() throws Exception {
    state.putTask("ABC-1", reviewPending);

    verdicts.act("ABC-1", reviewPending, guardInverted, acting);

    verify(sessions).writeTaskContext(eq("ABC-1"), contains("the guard is inverted"));
    verify(ship, never()).ship(anyString(), any());
  }

  @Test
  void takesNotReadyRoundBackToWorkSoTheFixedOneIsReadAgain() throws Exception {
    state.putTask("ABC-1", reviewPending);

    Acted moved = verdicts.act("ABC-1", reviewPending, guardInverted, acting);

    assertThat(moved.didMove()).isTrue();
    assertThat(state.task("ABC-1").orElseThrow().standing().status())
        .isEqualTo(TaskStatus.IN_PROGRESS);
  }

  @Test
  void signsTheMoveItsVerdictTookAsTheMasters() throws Exception {
    state.putTask("ABC-1", reviewPending);

    verdicts.act("ABC-1", reviewPending, guardInverted, acting);

    assertThat(state.task("ABC-1").orElseThrow().standing().history().getLast().origin())
        .isEqualTo(ActionOrigin.MASTER);
  }

  @Test
  void recordsMissItsVerdictSetOffAsTheMasters() throws Exception {
    TaskState task = aliasedTask("proj", root.toString(), TaskStatus.CI_POLLING).build();
    state.putTask("ABC-1", task);

    verdicts.act("ABC-1", task, guardInverted, acting);

    assertThat(Files.readString(root.resolve("records/misses.jsonl")))
        .contains("\"step\":\"round-not-ready\"", "\"by\":\"master\"");
  }

  @Test
  void settlesWhatNotReadyRoundSentBackSoTheNextRoundDoesNotReopenIt() throws Exception {
    state.putTask("ABC-1", reviewPending);

    verdicts.act("ABC-1", reviewPending, guardInverted, acting);

    verify(decisions)
        .record(reviewPending, "- [developer] Foo.java — the guard is inverted (behaviour)");
  }

  @Test
  void settlesNoRequestForEvidenceSoTheSessionsAnswerCanStillChangeIt() throws Exception {
    state.putTask("ABC-1", reviewPending);

    verdicts.act(
        "ABC-1", reviewPending, masterVerdicts().unprovenCallerBesideGuardInverted(1), acting);

    verify(decisions)
        .record(reviewPending, "- [developer] Foo.java — the guard is inverted (behaviour)");
  }
}
