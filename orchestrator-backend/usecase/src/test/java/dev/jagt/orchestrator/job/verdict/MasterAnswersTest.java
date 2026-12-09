package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Press;
import dev.jagt.orchestrator.service.OriginContext;
import dev.jagt.orchestrator.service.master.PanelDecision;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.service.turn.TaskMovedOn;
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

  private FakeMasterVerdictWorld world;

  @BeforeEach
  void setUp() throws Exception {
    world = new FakeMasterVerdictWorld(root);
  }

  @Test
  void dropsTheAnswerToQuestionTheSessionMovedOnFromWhileTheMasterRead() throws Exception {
    world.getState().putTask("ABC-1", world.getReviewPending());
    world
        .getState()
        .updateTask(
            "ABC-1",
            live -> live.withWork(w -> w.withTurn(live.work().turnOrNone().closed(2_000))));

    assertThatThrownBy(() ->
            world
                .getAnswers()
                .answered(
                    "ABC-1",
                    world.getReviewPending(),
                    "keep v2?",
                    new PanelDecision("keep v2 beside v3", "", Press.NONE)))
        .isInstanceOf(TaskMovedOn.class);

    verify(world.getSessions(), never()).writeTaskContext(anyString(), anyString());
    verify(world.getDecisions(), never()).answered(any());
  }

  @Test
  void putsTheSessionBackToWorkOnTheAnswerTheMasterGaveIt() throws Exception {
    world.getState().putTask("ABC-1", world.getReviewPending());

    boolean moved =
        world
            .getAnswers()
            .answered(
                "ABC-1",
                world.getReviewPending(),
                "keep v2?",
                new PanelDecision("keep v2 beside v3", "", Press.NONE));

    assertThat(moved).isTrue();
    assertThat(world.getState().task("ABC-1").orElseThrow())
        .returns(TaskStatus.IN_PROGRESS, taskState -> taskState.standing().status())
        .returns("master answered the question", taskState -> taskState.standing().message());
  }

  @Test
  void keepsTheDeployConflictHandOffStandingUnderTheAnswerToQuestion() throws Exception {
    TaskState task = aliasedTask("proj", root.toString(), TaskStatus.DEPLOY_CONFLICT).build();
    world.getState().putTask("ABC-42", task);

    world
        .getAnswers()
        .answered(
            "ABC-42",
            task,
            "keep both imports?",
            new PanelDecision("keep both imports", "", Press.NONE));

    verify(world.getSessions()).relayUnder(eq("ABC-42"), contains("keep both imports"));
    verify(world.getSessions(), never()).writeTaskContext(eq("ABC-42"), anyString());
  }

  @Test
  void answersTrueWhenTheAnswerWentBelowThePendingInstruction() throws Exception {
    TaskState task = aliasedTask("proj", root.toString(), TaskStatus.DEPLOY_CONFLICT).build();
    world.getState().putTask("ABC-42", task);

    boolean moved =
        world
            .getAnswers()
            .answered(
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
    world.getState().putTask("ABC-42", task);
    world
        .getAnswers()
        .answered(
            "ABC-42",
            task,
            "keep both imports?",
            new PanelDecision("keep both imports", "", Press.NONE));

    boolean moved =
        world
            .getAnswers()
            .answered(
                "ABC-42",
                world.getState().task("ABC-42").orElseThrow(),
                "keep both imports?",
                new PanelDecision("keep both imports", "", Press.NONE));

    assertThat(moved).isFalse();
  }

  @Test
  void keepsTheSessionOfStageCheckAnsweredAgainOverTheSameTree() throws Exception {
    world.getState().putTask("ABC-1", world.getReviewPending());

    world
        .getAnswers()
        .answered(
            "ABC-1",
            world.getReviewPending(),
            "override the gate?",
            new PanelDecision("refactor the shared block", "", Press.NONE));

    verify(world.getSessions())
        .writeTaskContext(eq("ABC-1"), contains("refactor the shared block"));
    verify(world.getSessions(), never()).relayFresh(anyString(), anyString());
  }

  @Test
  void recordsWhatTheMasterDecidedSoLaterRoundDoesNotReopenIt() throws Exception {
    world.getState().putTask("ABC-1", world.getReviewPending());

    world
        .getAnswers()
        .answered(
            "ABC-1",
            world.getReviewPending(),
            "keep v2?",
            new PanelDecision("keep v2\nbeside v3", "", Press.NONE));

    verify(world.getDecisions())
        .record(world.getReviewPending(), "- asked: keep v2? — decided: keep v2 beside v3");
    verify(world.getDecisions()).answered(world.getReviewPending());
  }

  @Test
  void answersNothingAndRecordsNothingWhenTheSessionAlreadyHoldsThatAnswer() throws Exception {
    world.getState().putTask("ABC-1", world.getReviewPending());
    OriginContext.as(
        ActionOrigin.MASTER,
        () ->
            world
                .getRelay()
                .relay(
                    "ABC-1",
                    Step.ANSWERED,
                    "The Master answered your question, standing in for the human:\n"
                        + "keep v2 beside v3",
                    StepRelay.Delivery.CONTEXT,
                    SessionStanding.of(world.getReviewPending())));

    boolean moved =
        world
            .getAnswers()
            .answered(
                "ABC-1",
                world.getState().task("ABC-1").orElseThrow(),
                "keep v2?",
                new PanelDecision("keep v2 beside v3", "", Press.NONE));

    assertThat(moved).isFalse();
    verify(world.getDecisions(), never()).record(any(), anyString());
  }

  @Test
  void opensNoTaskWhenTheMastersAnswerHoldsDoLine() throws Exception {
    world.getState().putTask("ABC-1", world.getReviewPending());

    world
        .getAnswers()
        .answered(
            "ABC-1",
            world.getReviewPending(),
            "a second request?",
            new PanelDecision(
                "drop the old keys here", "do proj drop the old keys from main", Press.NONE));

    verify(world.getSessions())
        .writeTaskContext(eq("ABC-1"), contains("Not opened: only the human opens a task."));
  }

  @Test
  void movesNothingOfAnAnsweredTaskThatIsGoneFromTheState() throws Exception {

    boolean moved =
        world
            .getAnswers()
            .answered(
                "ABC-1",
                world.getReviewPending(),
                "keep v2?",
                new PanelDecision("keep v2 beside v3", "", Press.NONE));

    assertThat(moved).isFalse();
  }
}
