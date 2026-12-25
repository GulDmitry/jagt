package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.job.verdict.TestMasterAnswersBuilder.masterAnswers;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.assistant.RoundReviewer.Press;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.SessionTyping;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.MasterDecisions;
import dev.jagt.orchestrator.service.master.PanelDecision;
import dev.jagt.orchestrator.service.relay.SessionRelay;
import dev.jagt.orchestrator.service.report.AgentStatusReports;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterAnswersReadsTest {

  @TempDir private Path root;

  private MasterAnswerPress answerPress;
  private MasterDecisions decisions;
  private ConfigFile.ArbiterConfig acting;
  private TaskState reviewPending;
  private StateService state;
  private MasterAnswers answers;

  @BeforeEach
  void setUp() throws Exception {
    answerPress = mock(MasterAnswerPress.class);
    decisions = spy(new MasterDecisions(mock(WorktreeChanges.class)));
    acting = new ConfigFile.ArbiterConfig("act", null, null, null, null);
    state = stateService().withRoot(root).build();
    TestMasterAnswersBuilder round = masterAnswers().withRoot(root);
    StepRelay relay = round.relay(state, mock(SessionRelay.class), mock(SessionTyping.class));
    reviewPending = round.reviewPending();
    answers = round.answers(relay, state, decisions, answerPress, mock(AgentStatusReports.class));
  }

  @Test
  void standsOnTheTreeTheAnswerPressReads() {
    when(answerPress.standing(reviewPending)).thenReturn(Optional.of("tree"));

    Optional<String> standing = answers.standing(reviewPending);

    assertThat(standing).contains("tree");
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
  void reportsAnAnswerCountOverTheTreeAsTheDecisionsHoldIt() throws Exception {
    state.putTask("ABC-1", reviewPending);
    doReturn(3).when(decisions).answersOverThisTree(reviewPending);

    assertThat(answers.answersOverThisTree(reviewPending)).isEqualTo(3);
  }
}
