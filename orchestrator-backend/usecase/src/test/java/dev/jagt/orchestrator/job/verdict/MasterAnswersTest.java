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

import dev.jagt.orchestrator.port.assistant.RoundReviewer.Press;
import dev.jagt.orchestrator.service.SessionTyping;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.MasterDecisions;
import dev.jagt.orchestrator.service.master.PanelDecision;
import dev.jagt.orchestrator.service.relay.SessionRelay;
import dev.jagt.orchestrator.service.report.AgentStatusReports;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.service.turn.TaskMovedOn;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterAnswersTest {

  @TempDir private Path root;

  private SessionRelay sessions;
  private MasterDecisions decisions;
  private TaskState reviewPending;
  private StateService state;
  private MasterAnswers answers;

  @BeforeEach
  void setUp() throws Exception {
    sessions = mock(SessionRelay.class);
    decisions = spy(new MasterDecisions(mock(WorktreeChanges.class)));
    state = stateService().withRoot(root).build();
    TestMasterAnswersBuilder round = masterAnswers().withRoot(root);
    SessionTyping typing = mock(SessionTyping.class);
    StepRelay relay = round.relay(state, sessions, typing);
    reviewPending = round.reviewPending();
    MasterAnswerPress answerPress = mock(MasterAnswerPress.class);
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

    Acted moved =
        answers.answered(
            "ABC-1",
            reviewPending,
            "keep v2?",
            new PanelDecision("keep v2 beside v3", "", Press.NONE));

    assertThat(moved.didMove()).isTrue();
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

    Acted moved =
        answers.answered(
            "ABC-42",
            task,
            "keep both imports?",
            new PanelDecision("keep both imports", "", Press.NONE));

    assertThat(moved.didMove()).isTrue();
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

    Acted moved =
        answers.answered(
            "ABC-42",
            state.task("ABC-42").orElseThrow(),
            "keep both imports?",
            new PanelDecision("keep both imports", "", Press.NONE));

    assertThat(moved.didMove()).isFalse();
  }
}
