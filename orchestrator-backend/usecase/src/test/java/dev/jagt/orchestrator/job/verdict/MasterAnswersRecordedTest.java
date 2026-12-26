package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.job.verdict.TestMasterAnswersBuilder.masterAnswers;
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

import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Press;
import dev.jagt.orchestrator.service.OriginContext;
import dev.jagt.orchestrator.service.SessionTyping;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.MasterDecisions;
import dev.jagt.orchestrator.service.master.PanelDecision;
import dev.jagt.orchestrator.service.relay.SessionRelay;
import dev.jagt.orchestrator.service.report.AgentStatusReports;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.Step;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterAnswersRecordedTest {

  @TempDir private Path root;

  private SessionRelay sessions;
  private MasterDecisions decisions;
  private TaskState reviewPending;
  private StateService state;
  private StepRelay relay;
  private MasterAnswers answers;

  @BeforeEach
  void setUp() throws Exception {
    sessions = mock(SessionRelay.class);
    decisions = spy(new MasterDecisions(mock(WorktreeChanges.class)));
    state = stateService().withRoot(root).build();
    TestMasterAnswersBuilder round = masterAnswers().withRoot(root);
    SessionTyping typing = mock(SessionTyping.class);
    relay = round.relay(state, sessions, typing);
    reviewPending = round.reviewPending();
    MasterAnswerPress answerPress = mock(MasterAnswerPress.class);
    answers = round.answers(relay, state, decisions, answerPress, mock(AgentStatusReports.class));
  }

  @Test
  void keepsTheSessionOfStageCheckAnsweredAgainOverTheSameTree() throws Exception {
    state.putTask("ABC-1", reviewPending);

    answers.answered(
        "ABC-1",
        reviewPending,
        "override the gate?",
        new PanelDecision("refactor the shared block", "", Press.NONE));

    verify(sessions).writeTaskContext(eq("ABC-1"), contains("refactor the shared block"));
    verify(sessions, never()).relayFresh(anyString(), anyString());
  }

  @Test
  void recordsWhatTheMasterDecidedSoLaterRoundDoesNotReopenIt() throws Exception {
    state.putTask("ABC-1", reviewPending);

    answers.answered(
        "ABC-1",
        reviewPending,
        "keep v2?",
        new PanelDecision("keep v2\nbeside v3", "", Press.NONE));

    verify(decisions).record(reviewPending, "- asked: keep v2? — decided: keep v2 beside v3");
    verify(decisions).answered(reviewPending);
  }

  @Test
  void answersNothingAndRecordsNothingWhenTheSessionAlreadyHoldsThatAnswer() throws Exception {
    state.putTask("ABC-1", reviewPending);
    OriginContext.as(
        ActionOrigin.MASTER,
        () ->
            relay.relay(
                "ABC-1",
                Step.ANSWERED,
                "The Master answered your question, standing in for the human:\n"
                    + "keep v2 beside v3",
                StepRelay.Delivery.CONTEXT,
                SessionStanding.of(reviewPending)));

    Acted moved =
        answers.answered(
            "ABC-1",
            state.task("ABC-1").orElseThrow(),
            "keep v2?",
            new PanelDecision("keep v2 beside v3", "", Press.NONE));

    assertThat(moved.didMove()).isFalse();
    verify(decisions, never()).record(any(), anyString());
  }

  @Test
  void opensNoTaskWhenTheMastersAnswerHoldsDoLine() throws Exception {
    state.putTask("ABC-1", reviewPending);

    answers.answered(
        "ABC-1",
        reviewPending,
        "a second request?",
        new PanelDecision(
            "drop the old keys here", "do proj drop the old keys from main", Press.NONE));

    verify(sessions)
        .writeTaskContext(eq("ABC-1"), contains("Not opened: only the human opens a task."));
  }

  @Test
  void movesNothingOfAnAnsweredTaskThatIsGoneFromTheState() throws Exception {

    Acted moved =
        answers.answered(
            "ABC-1",
            reviewPending,
            "keep v2?",
            new PanelDecision("keep v2 beside v3", "", Press.NONE));

    assertThat(moved.didMove()).isFalse();
  }
}
