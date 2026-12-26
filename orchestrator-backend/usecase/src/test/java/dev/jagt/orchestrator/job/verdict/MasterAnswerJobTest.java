package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.job.TestMasterAnswerTaskBuilder.askingTask;
import static dev.jagt.orchestrator.job.verdict.TestMasterAnswerJobBuilder.masterAnswerJob;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.spi.ILoggingEvent;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Press;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.PanelAnswer;
import dev.jagt.orchestrator.service.master.PanelDecision;
import dev.jagt.orchestrator.service.master.PanelUndecided;
import dev.jagt.orchestrator.service.turn.TaskMovedOn;
import dev.jagt.orchestrator.service.turn.TurnMarks;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterAnswerJobTest {

  @TempDir private Path root;

  private PanelAnswer panel;
  private MasterAnswers answers;
  private StateService state;
  private MasterAnswerJob job;

  @BeforeEach
  void setUp() {
    state = stateService().withRoot(root).build();
    panel = mock(PanelAnswer.class);
    answers = mock(MasterAnswers.class);
    job = masterAnswerJob().build(state, panel, answers);
    when(answers.decided(anyString(), any(), anyString(), any(), any(), any()))
        .thenReturn(Acted.moved());
  }

  @Test
  void answersSessionThatStoppedToAskWhereTheMasterStandsInForTheHuman() {
    TaskState asking = askingTask().build();
    state.putTask("ABC-1", asking);
    when(panel.answer(eq("ABC-1"), any(), anyString(), any(), anyBoolean()))
        .thenReturn(new PanelDecision("keep v2 beside v3", "", Press.NONE));

    job.run();

    verify(answers)
        .decided(
            eq("ABC-1"),
            eq(asking),
            eq("keep v2?"),
            eq(new PanelDecision("keep v2 beside v3", "", Press.NONE)),
            any(),
            any());
  }

  @Test
  void endsTheRunForTheRunnerAndMarksNothingUnansweredOnTaskWhoseTurnMovedOnWhileTheMasterRead() {
    state.putTask("ABC-1", askingTask().build());
    when(panel.answer(eq("ABC-1"), any(), anyString(), any(), anyBoolean()))
        .thenReturn(new PanelDecision("keep v2 beside v3", "", Press.NONE));
    when(answers.decided(anyString(), any(), anyString(), any(), any(), any()))
        .thenThrow(new TaskMovedOn("ABC-1"));

    assertThatThrownBy(job::run).isInstanceOf(TaskMovedOn.class);

    assertThat(state.task("ABC-1").orElseThrow().work().arbiterOrNone().unanswered()).isEmpty();
  }

  @Test
  void answersNothingForSessionThatIsWorkingAndAsksNothing() {
    state.putTask(
        "ABC-1", askingTask().withMessage("working").withReport(AgentReport.PLAIN).build());

    job.run();

    verify(panel, never()).answer(anyString(), any(), anyString(), any(), anyBoolean());
  }

  @Test
  void answersNoRepositoryRequestInProseWhereTheMasterHoldsTheRight() {
    state.putTask(
        "ABC-1",
        askingTask().withMessage("needs the registry").withRepoRequest("registry").build());

    job.run();

    verify(panel, never()).answer(anyString(), any(), anyString(), any(), anyBoolean());
    assertThat(state.task("ABC-1").orElseThrow().work().arbiterOrNone().unanswered())
        .isEqualTo(TurnMarks.asked(state.task("ABC-1").orElseThrow()));
  }

  @Test
  void namesWhyTheMastersAnswerWasUnusable() {
    state.putTask("ABC-1", askingTask().build());
    when(panel.answer(eq("ABC-1"), any(), anyString(), any(), anyBoolean()))
        .thenReturn(new PanelUndecided("the worktree could not be listed"));
    try (FakeLogCapture log = new FakeLogCapture(MasterAsker.class)) {
      job.run();

      ILoggingEvent unusable =
          assertThat(log.events())
              .filteredOn(ILoggingEvent::getMessage, "master answer unusable")
              .singleElement()
              .actual();
      assertThat(unusable.getKeyValuePairs())
          .anySatisfy(pair -> {
            assertThat(pair.key).isEqualTo("cause");
            assertThat(pair.value).isEqualTo("the worktree could not be listed");
          });
    }
  }
}
