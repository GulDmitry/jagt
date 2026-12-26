package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.job.verdict.TestMasterAnswersBuilder.masterAnswers;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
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
import dev.jagt.orchestrator.task.observe.Writing;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterAnswersWritingTest {

  @TempDir private Path root;

  private MasterDecisions decisions;
  private ConfigFile.ArbiterConfig acting;
  private TaskState reviewPending;
  private MasterAnswers answers;

  @BeforeEach
  void setUp() throws Exception {
    SessionRelay sessions = mock(SessionRelay.class);
    decisions = spy(new MasterDecisions(mock(WorktreeChanges.class)));
    acting = new ConfigFile.ArbiterConfig("act", null, null, null, null);
    StateService state = stateService().withRoot(root).build();
    TestMasterAnswersBuilder round = masterAnswers().withRoot(root);
    StepRelay relay = round.relay(state, sessions, mock(SessionTyping.class));
    reviewPending = round.reviewPending();
    MasterAnswerPress answerPress = mock(MasterAnswerPress.class);
    answers = round.answers(relay, state, decisions, answerPress, mock(AgentStatusReports.class));
    state.putTask("ABC-1", reviewPending);
    when(answerPress.press(
            eq("ABC-1"), eq(reviewPending), eq(new Press.Move("ship")), any(), eq(acting)))
        .thenReturn(MasterAnswerPress.Result.PRESSED);
  }

  @Test
  @Tag("scenario:unattended-work/a-task-moved-on-while-a-job-read-it")
  void answersMovedAndGoneWhereThePressWasMadeAndDoneRemovedTheWorktree() {
    doReturn(new Writing.Gone("/removed")).when(decisions).record(any(), anyString());

    Acted decided =
        answers.decided(
            "ABC-1",
            reviewPending,
            "ship to push?",
            new PanelDecision("ship it", "", new Press.Move("ship")),
            Optional.of("tree"),
            acting);

    assertThat(decided).isEqualTo(new Acted(true, new Writing.Gone("/removed")));
  }

  @Test
  @Tag("scenario:unattended-work/a-job-handles-a-failure-itself")
  void answersMovedAndUnwrittenWhereThePressWasMadeAndTheAnswerCouldNotBeCounted() {
    doReturn(new Writing.Unwritten("disk full")).when(decisions).answered(reviewPending);

    Acted decided =
        answers.decided(
            "ABC-1",
            reviewPending,
            "ship to push?",
            new PanelDecision("ship it", "", new Press.Move("ship")),
            Optional.of("tree"),
            acting);

    assertThat(decided).isEqualTo(new Acted(true, new Writing.Unwritten("disk full")));
  }
}
