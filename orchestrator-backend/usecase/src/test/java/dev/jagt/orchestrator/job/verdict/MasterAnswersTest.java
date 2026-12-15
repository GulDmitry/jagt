package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.job.verdict.TestMasterAnswersBuilder.masterAnswers;
import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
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
import dev.jagt.orchestrator.service.SessionRelay;
import dev.jagt.orchestrator.service.SessionTyping;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.MasterDecisions;
import dev.jagt.orchestrator.service.master.PanelDecision;
import dev.jagt.orchestrator.service.report.AgentStatusReports;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.service.turn.TaskMovedOn;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.Step;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterAnswersTest {

  @TempDir private Path root;

  private SessionRelay sessions;
  private SessionTyping typing;
  private MasterAnswerPress answerPress;
  private MasterDecisions decisions;
  private TaskState reviewPending;
  private StateService state;
  private StepRelay relay;
  private MasterAnswers answers;

  @BeforeEach
  void setUp() throws Exception {
    sessions = mock(SessionRelay.class);
    typing = mock(SessionTyping.class);
    answerPress = mock(MasterAnswerPress.class);
    decisions = spy(new MasterDecisions(mock(WorktreeChanges.class)));
    state = stateService().withRoot(root).build();
    TestMasterAnswersBuilder round = masterAnswers().withRoot(root);
    relay = round.relay(state, sessions, typing);
    reviewPending = round.reviewPending();
    answers = round.answers(relay, state, decisions, answerPress, mock(AgentStatusReports.class));
  }

  @Test
  void dropsTheAnswerToQuestionTheSessionMovedOnFromWhileTheMasterRead() throws Exception {
    state.putTask("ABC-1", reviewPending);
    state.updateTask(
        "ABC-1", live -> live.withWork(w -> w.withTurn(live.work().turnOrNone().closed(2_000))));

    assertThatThrownBy(() ->
            answers.answered(
                "ABC-1",
                reviewPending,
                "keep v2?",
                new PanelDecision("keep v2 beside v3", "", Press.NONE)))
        .isInstanceOf(TaskMovedOn.class);

    verify(sessions, never()).writeTaskContext(anyString(), anyString());
    verify(decisions, never()).answered(any());
  }

  @Test
  void putsTheSessionBackToWorkOnTheAnswerTheMasterGaveIt() throws Exception {
    state.putTask("ABC-1", reviewPending);

    boolean moved =
        answers.answered(
            "ABC-1",
            reviewPending,
            "keep v2?",
            new PanelDecision("keep v2 beside v3", "", Press.NONE));

    assertThat(moved).isTrue();
    assertThat(state.task("ABC-1").orElseThrow())
        .returns(TaskStatus.IN_PROGRESS, taskState -> taskState.standing().status())
        .returns("master answered the question", taskState -> taskState.standing().message());
  }

  @Test
  void keepsTheDeployConflictHandOffStandingUnderTheAnswerToQuestion() throws Exception {
    TaskState task = aliasedTask("proj", root.toString(), TaskStatus.DEPLOY_CONFLICT).build();
    state.putTask("ABC-42", task);

    answers.answered(
        "ABC-42",
        task,
        "keep both imports?",
        new PanelDecision("keep both imports", "", Press.NONE));

    verify(sessions).relayUnder(eq("ABC-42"), contains("keep both imports"));
    verify(sessions, never()).writeTaskContext(eq("ABC-42"), anyString());
  }

  @Test
  void answersTrueWhenTheAnswerWentBelowThePendingInstruction() throws Exception {
    TaskState task = aliasedTask("proj", root.toString(), TaskStatus.DEPLOY_CONFLICT).build();
    state.putTask("ABC-42", task);

    boolean moved =
        answers.answered(
            "ABC-42",
            task,
            "keep both imports?",
            new PanelDecision("keep both imports", "", Press.NONE));

    assertThat(moved).isTrue();
  }

  @Test
  void answersFalseWhenTheSessionAlreadyHoldsTheAnswerGivenBelowThePendingInstruction()
      throws Exception {
    TaskState task = aliasedTask("proj", root.toString(), TaskStatus.DEPLOY_CONFLICT).build();
    state.putTask("ABC-42", task);
    answers.answered(
        "ABC-42",
        task,
        "keep both imports?",
        new PanelDecision("keep both imports", "", Press.NONE));

    boolean moved =
        answers.answered(
            "ABC-42",
            state.task("ABC-42").orElseThrow(),
            "keep both imports?",
            new PanelDecision("keep both imports", "", Press.NONE));

    assertThat(moved).isFalse();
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

    boolean moved =
        answers.answered(
            "ABC-1",
            state.task("ABC-1").orElseThrow(),
            "keep v2?",
            new PanelDecision("keep v2 beside v3", "", Press.NONE));

    assertThat(moved).isFalse();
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

    boolean moved =
        answers.answered(
            "ABC-1",
            reviewPending,
            "keep v2?",
            new PanelDecision("keep v2 beside v3", "", Press.NONE));

    assertThat(moved).isFalse();
  }
}
