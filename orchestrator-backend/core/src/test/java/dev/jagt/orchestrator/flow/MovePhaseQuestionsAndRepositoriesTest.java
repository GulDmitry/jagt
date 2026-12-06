package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.view.Attention;
import dev.jagt.orchestrator.flow.view.Owner;
import dev.jagt.orchestrator.flow.view.RoundState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class MovePhaseQuestionsAndRepositoriesTest {

  private final FlowRules rules = new FlowRules(new TaskChart(Composition.builtIn()));

  @Test
  void asksTheHumanToAnswerTheSessionWhereItStoppedOnQuestion() {
    Move move =
        Move.forTask(
            rules,
            TaskStatus.IN_PROGRESS,
            Facts.defaults(),
            RoundState.of(AgentReport.QUESTION, false),
            false);

    assertThat(move.owner()).isEqualTo(Owner.YOU);
    assertThat(move.ask()).isEqualTo("answer the session");
  }

  @Test
  void asksTheHumanToReviewTheRoundWhereTheQuestionCameBackWithTheHandBack() {
    Move move =
        Move.forTask(
            rules,
            TaskStatus.REVIEW_PENDING,
            Facts.defaults().withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true)),
            RoundState.of(AgentReport.QUESTION, false),
            false);

    assertThat(move.ask()).isEqualTo("review the round");
  }

  @Test
  void asksNothingOfHumanWhileTheAgentIsWorking() {
    Move move =
        Move.forTask(rules, TaskStatus.IN_PROGRESS, Facts.defaults(), RoundState.NONE, false);

    assertThat(move.ask()).isNull();
  }

  @ParameterizedTest
  @EnumSource(
      value = TaskStatus.class,
      names = {"IN_PROGRESS", "REVIEW_PENDING", "CI_FAILED"})
  void putsAddRepoOnTheQuestionOfSessionAskingForRepository(TaskStatus status) {
    Move move =
        Move.forTask(
            rules,
            status,
            Facts.defaults().withWorkspace(Facts.Workspace.defaults().withRepoRequested(true)),
            RoundState.of(AgentReport.QUESTION, false),
            false);

    assertThat(move.owner()).isEqualTo(Owner.YOU);
    assertThat(move.attention()).isEqualTo(Attention.REQUIRED);
    assertThat(move.primary()).isEqualTo(TaskAction.ADD_REPO);
    assertThat(move.actions()).contains(TaskAction.ADD_REPO, TaskAction.FOCUS);
  }

  @Test
  void keepsFocusOnTheQuestionOfSessionAskingForNothingTheBoardCanAdd() {
    Move move =
        Move.forTask(
            rules,
            TaskStatus.IN_PROGRESS,
            Facts.defaults(),
            RoundState.of(AgentReport.QUESTION, false),
            false);

    assertThat(move.primary()).isEqualTo(TaskAction.FOCUS);
    assertThat(move.actions()).doesNotContain(TaskAction.ADD_REPO);
  }

  @Test
  void offersNoAddRepoOnceTheSessionIsWorkingAgainWhateverRequestIsLeftOnTheTask() {
    Move move =
        Move.forTask(
            rules,
            TaskStatus.IN_PROGRESS,
            Facts.defaults().withWorkspace(Facts.Workspace.defaults().withRepoRequested(true)),
            RoundState.NONE,
            false);

    assertThat(move.primary()).isEqualTo(TaskAction.FOCUS);
  }

  @ParameterizedTest
  @EnumSource(
      value = TaskStatus.class,
      names = {"REVIEWED", "APPROVED"})
  void offersTheCloseQuietlyOnceEveryRequestIsMerged(TaskStatus status) {
    Move move =
        Move.forTask(
            rules,
            status,
            Facts.defaults()
                .withDelivery(
                    Facts.Delivery.defaults().withHasReviewRequest(true).withRequestMerged(true)),
            RoundState.NONE,
            false);

    assertThat(move.owner()).isEqualTo(Owner.YOU);
    assertThat(move.attention()).isEqualTo(Attention.OPTIONAL);
    assertThat(move.ask()).isEqualTo("you can close the task");
    assertThat(move.primary()).isEqualTo(TaskAction.DONE);
  }

  @Test
  void advisesTheDeployOfTaskShippedWithoutRequestSinceNoReviewIsOpenOnIt() {
    Move move =
        Move.forTask(
            rules,
            TaskStatus.REVIEW_PENDING,
            Facts.defaults().withDelivery(Facts.Delivery.defaults().withShippedNoRequest(true)),
            RoundState.NONE,
            false);

    assertThat(move.primary()).isEqualTo(TaskAction.DEPLOY);
    assertThat(move.actions()).contains(TaskAction.DEPLOY);
  }

  @Test
  void offersNoDeployToTaskAtReviewPendingThatWasNeitherShippedNorRequested() {
    Move move =
        Move.forTask(rules, TaskStatus.REVIEW_PENDING, Facts.defaults(), RoundState.NONE, false);

    assertThat(move.actions()).doesNotContain(TaskAction.DEPLOY);
  }
}
