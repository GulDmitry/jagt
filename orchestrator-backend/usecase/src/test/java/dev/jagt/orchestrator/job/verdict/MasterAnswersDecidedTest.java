package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.job.verdict.TestMasterAnswersBuilder.masterAnswers;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.assistant.RoundReviewer.Press;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.SessionRelay;
import dev.jagt.orchestrator.service.SessionTyping;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.MasterDecisions;
import dev.jagt.orchestrator.service.master.PanelDecision;
import dev.jagt.orchestrator.service.report.AgentStatusReports;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentMatchers;

class MasterAnswersDecidedTest {

  @TempDir private Path root;

  private SessionRelay sessions;
  private SessionTyping typing;
  private MasterAnswerPress answerPress;
  private MasterDecisions decisions;
  private ConfigFile.ArbiterConfig acting;
  private TaskState reviewPending;
  private StateService state;
  private MasterAnswers answers;

  @BeforeEach
  void setUp() throws Exception {
    sessions = mock(SessionRelay.class);
    typing = mock(SessionTyping.class);
    answerPress = mock(MasterAnswerPress.class);
    decisions = spy(new MasterDecisions(mock(WorktreeChanges.class)));
    acting = new ConfigFile.ArbiterConfig("act", null, null, null, null);
    state = stateService().withRoot(root).build();
    TestMasterAnswersBuilder round = masterAnswers().withRoot(root);
    StepRelay relay = round.relay(state, sessions, typing);
    reviewPending = round.reviewPending();
    answers = round.answers(relay, state, decisions, answerPress, mock(AgentStatusReports.class));
  }

  @Test
  void relaysNoAnswerTextWhereTheAnswerIsMovePressedByTheMaster() throws Exception {
    state.putTask("ABC-1", reviewPending);
    when(answerPress.press(
            ArgumentMatchers.eq("ABC-1"),
            ArgumentMatchers.eq(reviewPending),
            ArgumentMatchers.eq(new Press.Move("ship")),
            ArgumentMatchers.any(),
            ArgumentMatchers.eq(acting)))
        .thenReturn(MasterAnswerPress.Result.PRESSED);

    boolean decided =
        answers.decided(
            "ABC-1",
            reviewPending,
            "ship to push?",
            new PanelDecision("ship it", "", new Press.Move("ship")),
            Optional.of("tree"),
            acting);

    assertThat(decided).isTrue();
    verify(sessions, never()).writeTaskContext(eq("ABC-1"), anyString());
    verify(sessions, never()).relayUnder(eq("ABC-1"), anyString());
    verify(decisions).record(eq(reviewPending), contains("pressed ship"));
    verify(decisions).answered(reviewPending);
  }

  @Test
  void standsOnTheTreeTheAnswerPressReads() {
    when(answerPress.standing(reviewPending)).thenReturn(Optional.of("tree"));

    Optional<String> standing = answers.standing(reviewPending);

    assertThat(standing).contains("tree");
  }

  @Test
  void relaysTheAnswerTextWhereTheAnswerIsNoMoveTheMasterHolds() throws Exception {
    state.putTask("ABC-1", reviewPending);
    when(answerPress.press(
            ArgumentMatchers.eq("ABC-1"),
            ArgumentMatchers.eq(reviewPending),
            ArgumentMatchers.eq(new Press.Move("ship")),
            ArgumentMatchers.any(),
            ArgumentMatchers.eq(acting)))
        .thenReturn(MasterAnswerPress.Result.WORDS);

    boolean decided =
        answers.decided(
            "ABC-1",
            reviewPending,
            "ship to push?",
            new PanelDecision("ship it", "", new Press.Move("ship")),
            Optional.of("tree"),
            acting);

    assertThat(decided).isTrue();
    verify(sessions).writeTaskContext(eq("ABC-1"), contains("ship it"));
  }

  @Test
  void namesTheMovesItsCasesAllowWhereTheDecisionPressedOneMoveNoCaseAllows() {
    PanelDecision deploy = new PanelDecision("deploy it", "", new Press.Move("deploy"));
    when(answerPress.notAllowed(reviewPending, new Press.Move("deploy"), acting))
        .thenReturn(Optional.of(List.of("ship")));

    Optional<List<String>> allowed = answers.notAllowed(reviewPending, deploy, acting);

    assertThat(allowed).contains(List.of("ship"));
  }

  @Test
  void keepsTheQuestionForTheHumanWhereTheMoveTheMasterHoldsWasRefused() throws Exception {
    state.putTask("ABC-1", reviewPending);
    when(answerPress.press(
            ArgumentMatchers.eq("ABC-1"),
            ArgumentMatchers.eq(reviewPending),
            ArgumentMatchers.eq(new Press.Move("ship")),
            ArgumentMatchers.any(),
            ArgumentMatchers.eq(acting)))
        .thenReturn(MasterAnswerPress.Result.REFUSED);

    boolean decided =
        answers.decided(
            "ABC-1",
            reviewPending,
            "ship to push?",
            new PanelDecision("ship it", "", new Press.Move("ship")),
            Optional.of("tree"),
            acting);

    assertThat(decided).isFalse();
    verify(sessions, never()).writeTaskContext(eq("ABC-1"), anyString());
  }

  @Test
  void tellsTheSessionTheInstructionOfStopTheMasterLiftedAndLeavesItAtWork() throws Exception {
    state.putTask("ABC-1", reviewPending);

    boolean told = answers.stopReturned("ABC-1", reviewPending, "fix the fixture, not the test");

    assertThat(told).isTrue();
    verify(sessions).writeTaskContext(eq("ABC-1"), contains("fix the fixture, not the test"));
    assertThat(state.task("ABC-1").orElseThrow().standing().status())
        .isEqualTo(TaskStatus.IN_PROGRESS);
  }

  @Test
  void reportsAnAnswerCountOverTheTreeAsTheDecisionsHoldIt() throws Exception {
    state.putTask("ABC-1", reviewPending);
    doReturn(3).when(decisions).answersOverThisTree(reviewPending);

    assertThat(answers.answersOverThisTree(reviewPending)).isEqualTo(3);
  }
}
