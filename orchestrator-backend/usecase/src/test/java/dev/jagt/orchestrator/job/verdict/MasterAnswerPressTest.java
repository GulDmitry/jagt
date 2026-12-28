package dev.jagt.orchestrator.job.verdict;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.MasterCases;
import dev.jagt.orchestrator.config.role.CaseBook;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.job.master.MasterShip;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Press;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class MasterAnswerPressTest {

  private final MasterShip ship = mock(MasterShip.class);
  private final MasterCases masterCases = mock(MasterCases.class);
  private final MasterAnswerPress answers = new MasterAnswerPress(ship, masterCases);
  private final TaskState task =
      TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build();
  private final ConfigFile.ArbiterConfig acting =
      new ConfigFile.ArbiterConfig(
          "act", null, null, List.of("scope", "plan", "replan", "deploy", "revert"), null);

  @Test
  void shipsWhereTheAnswerIsShipTheMasterHoldsAndTheTreeStandsAsRead() {
    when(ship.standing(task)).thenReturn(Optional.of("tree"));
    when(ship.press("ABC-42", task, TaskAction.SHIP)).thenReturn(true);

    MasterAnswerPress.Result result =
        answers.press("ABC-42", task, new Press.Move("ship"), Optional.of("tree"), acting);

    assertThat(result).isEqualTo(MasterAnswerPress.Result.PRESSED);
  }

  @Test
  void deploysWhereTheAnswerIsDeployTheMasterHolds() {
    ConfigFile.ArbiterConfig holdingDeploy =
        new ConfigFile.ArbiterConfig("act", null, null, List.of(), null);
    when(ship.standing(task)).thenReturn(Optional.of("tree"));
    when(ship.press("ABC-42", task, TaskAction.DEPLOY)).thenReturn(true);

    MasterAnswerPress.Result result =
        answers.press("ABC-42", task, new Press.Move("deploy"), Optional.of("tree"), holdingDeploy);

    assertThat(result).isEqualTo(MasterAnswerPress.Result.PRESSED);
  }

  @Test
  void reportsRefusedWhereTheMoveTheMasterHoldsWasRefused() {
    when(ship.standing(task)).thenReturn(Optional.of("tree"));
    when(ship.press("ABC-42", task, TaskAction.SHIP)).thenReturn(false);

    MasterAnswerPress.Result result =
        answers.press("ABC-42", task, new Press.Move("ship"), Optional.of("tree"), acting);

    assertThat(result).isEqualTo(MasterAnswerPress.Result.REFUSED);
  }

  @ParameterizedTest
  @ValueSource(strings = {"deploy", "lift", "keep v2", ""})
  void relaysWordsWhereTheAnswerIsNoMoveTheMasterHolds(String move) {
    when(ship.standing(task)).thenReturn(Optional.of("tree"));

    MasterAnswerPress.Result result =
        answers.press("ABC-42", task, Press.ofId(move), Optional.of("tree"), acting);

    assertThat(result).isEqualTo(MasterAnswerPress.Result.WORDS);
    verify(ship, never()).press(any(), any(), any());
  }

  @Test
  void relaysWordsWhereTheHumanKeepsShip() {
    ConfigFile.ArbiterConfig keepingShip =
        new ConfigFile.ArbiterConfig("act", null, null, List.of("ship"), null);
    when(ship.standing(task)).thenReturn(Optional.of("tree"));

    MasterAnswerPress.Result result =
        answers.press("ABC-42", task, new Press.Move("ship"), Optional.of("tree"), keepingShip);

    assertThat(result).isEqualTo(MasterAnswerPress.Result.WORDS);
    verify(ship, never()).press(any(), any(), any());
  }

  @Test
  void pressesNothingWhereTheTreeOrTheDraftsChangedAfterTheMasterReadThem() {
    when(ship.standing(task)).thenReturn(Optional.of("tree and new drafts"));

    MasterAnswerPress.Result result =
        answers.press("ABC-42", task, new Press.Move("ship"), Optional.of("tree"), acting);

    assertThat(result).isEqualTo(MasterAnswerPress.Result.WORDS);
    verify(ship, never()).press(any(), any(), any());
  }

  @Test
  void pressesNothingWhereGitCouldNotReadTheTreeForTheAnswer() {
    when(ship.standing(task)).thenReturn(Optional.empty());

    MasterAnswerPress.Result result =
        answers.press("ABC-42", task, new Press.Move("ship"), Optional.empty(), acting);

    assertThat(result).isEqualTo(MasterAnswerPress.Result.WORDS);
    verify(ship, never()).press(any(), any(), any());
  }

  @Test
  void namesTheMovesItsCasesAllowWhereNoCaseAllowsTheMoveTheMasterPressed() {
    when(masterCases.book())
        .thenReturn(
            CaseBook.parseMoves(
                "roles/master/cases.md",
                """
                ## deploy

                move: deploy
                at: APPROVED
                by: master
                The Master deploys it.

                ## ship

                move: ship
                at: REVIEW_PENDING
                by: master
                The Master ships it.
                """));

    Optional<List<String>> allowed =
        answers.notAllowed(
            task,
            new Press.Move("deploy"),
            new ConfigFile.ArbiterConfig("act", null, null, List.of(), null));

    assertThat(allowed).contains(List.of("ship"));
  }

  @Test
  void namesNoRefusalWhereOneCaseAllowsTheMoveAtTheStatus() {
    when(masterCases.book())
        .thenReturn(
            CaseBook.parseMoves(
                "roles/master/cases.md",
                "## ship\n\nmove: ship\nat: REVIEW_PENDING\nby: master\nThe Master ships it.\n"));

    assertThat(answers.notAllowed(task, new Press.Move("ship"), acting)).isEmpty();
  }

  @Test
  void namesNoRefusalWhereTheAnswerIsNoMoveTheMasterHolds() {
    assertThat(answers.notAllowed(task, Press.ofId("keep v2"), acting)).isEmpty();
  }
}
