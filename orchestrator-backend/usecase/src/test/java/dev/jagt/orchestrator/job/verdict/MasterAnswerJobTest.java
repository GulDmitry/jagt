package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.job.TestFlowReportsBuilder.flowReports;
import static dev.jagt.orchestrator.job.TestMasterAnswerTaskBuilder.askingTask;
import static dev.jagt.orchestrator.job.verdict.TestMasterAnswerJobBuilder.masterAnswerJob;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.spi.ILoggingEvent;
import dev.jagt.orchestrator.flow.FlowReports;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Press;
import dev.jagt.orchestrator.service.master.PanelDecision;
import dev.jagt.orchestrator.service.master.PanelUndecided;
import dev.jagt.orchestrator.service.turn.TaskMovedOn;
import dev.jagt.orchestrator.service.turn.TurnMarks;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterAnswerJobTest {

  @TempDir private Path root;

  private FakeMasterAnswerJobWorld world;

  @BeforeEach
  void setUp() throws Exception {
    world = new FakeMasterAnswerJobWorld(root);
  }

  @Test
  void answersSessionThatStoppedToAskWhereTheMasterStandsInForTheHuman() {
    TaskState asking = askingTask().build();
    world.getState().putTask("ABC-1", asking);
    when(world.getPanel().answer(eq("ABC-1"), any(), anyString(), any(), anyBoolean()))
        .thenReturn(new PanelDecision("keep v2 beside v3", "", Press.NONE));

    world.getJob().run();

    verify(world.getAnswers())
        .decided(
            eq("ABC-1"),
            eq(asking),
            eq("keep v2?"),
            eq(new PanelDecision("keep v2 beside v3", "", Press.NONE)),
            any(),
            any());
  }

  @Test
  void marksNothingUnansweredOnTaskWhoseTurnMovedOnWhileTheMasterRead() {
    world.getState().putTask("ABC-1", askingTask().build());
    when(world.getPanel().answer(eq("ABC-1"), any(), anyString(), any(), anyBoolean()))
        .thenReturn(new PanelDecision("keep v2 beside v3", "", Press.NONE));
    when(world.getAnswers().decided(anyString(), any(), anyString(), any(), any(), any()))
        .thenThrow(new TaskMovedOn("ABC-1"));

    world.getJob().run();

    assertThat(world.unansweredOf("ABC-1")).isEmpty();
  }

  @Test
  void changesTheApproachOnceThreeAnswersChangedNothingInTheTree() {
    TaskState asking =
        askingTask()
            .withStatus(TaskStatus.REVIEW_PENDING)
            .withMessage("override the gate?")
            .build();
    world.getState().putTask("ABC-1", asking);
    when(world.getAnswers().answersOverThisTree(asking)).thenReturn(3);
    when(world.getPanel().answer(eq("ABC-1"), any(), anyString(), any(), anyBoolean()))
        .thenReturn(new PanelUndecided("the read returned no findings"));

    world.getJob().run();

    verify(world.getPanel())
        .answer("ABC-1", asking, "override the gate?", masterAnswerJob().config().arbiter(), true);
  }

  @Test
  void answersNothingForSessionThatIsWorkingAndAsksNothing() {
    world
        .getState()
        .putTask(
            "ABC-1", askingTask().withMessage("working").withReport(AgentReport.PLAIN).build());

    world.getJob().run();

    verify(world.getPanel(), never()).answer(anyString(), any(), anyString(), any(), anyBoolean());
  }

  @Test
  void asksThePanelOnceAboutQuestionItsAnswerCouldNotBeActedOn() {
    TaskState asking = askingTask().build();
    world.getState().putTask("ABC-1", asking);
    when(world.getPanel().answer(eq("ABC-1"), any(), anyString(), any(), anyBoolean()))
        .thenReturn(new PanelUndecided("the read returned no findings"));
    world.getJob().run();
    world.getJob().run();

    verify(world.getPanel(), times(1)).answer(eq("ABC-1"), any(), anyString(), any(), anyBoolean());
  }

  @Test
  void namesWhyTheMastersAnswerWasUnusable() {
    world.getState().putTask("ABC-1", askingTask().build());
    when(world.getPanel().answer(eq("ABC-1"), any(), anyString(), any(), anyBoolean()))
        .thenReturn(new PanelUndecided("the worktree could not be listed"));
    try (FakeLogCapture log = new FakeLogCapture(MasterAnswerJob.class)) {
      world.getJob().run();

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

  @Test
  void asksThePanelOnceAboutQuestionWhoseAnswerTheSessionRefused() {
    TaskState asking = askingTask().build();
    world.getState().putTask("ABC-1", asking);
    when(world.getPanel().answer(eq("ABC-1"), any(), anyString(), any(), anyBoolean()))
        .thenReturn(new PanelDecision("keep v2", "", Press.NONE));
    when(world.getAnswers().decided(anyString(), any(), anyString(), any(), any(), any()))
        .thenReturn(false);
    world.getJob().run();
    world.getJob().run();

    verify(world.getPanel(), times(1)).answer(eq("ABC-1"), any(), anyString(), any(), anyBoolean());
  }

  @Test
  void answersNoRepositoryRequestInProseWhereTheMasterHoldsTheRight() {
    world
        .getState()
        .putTask(
            "ABC-1",
            askingTask().withMessage("needs the registry").withRepoRequest("registry").build());

    world.getJob().run();

    verify(world.getPanel(), never()).answer(anyString(), any(), anyString(), any(), anyBoolean());
    assertThat(world.unansweredOf("ABC-1"))
        .isEqualTo(TurnMarks.asked(world.getState().task("ABC-1").orElseThrow()));
  }

  @Test
  void answersTheSameQuestionAgainWhereTheSessionWorkedSinceTheMasterLeftItUnanswered() {
    final FlowReports reports = flowReports().build(world.getState(), new FakeClock());
    world
        .getState()
        .putTask("ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build());
    when(world.getPanel().answer(eq("ABC-1"), any(), anyString(), any(), anyBoolean()))
        .thenReturn(new PanelUndecided("the read returned no findings"));
    reports.report("ABC-1", TaskStatus.IN_PROGRESS, AgentReport.QUESTION, "keep v2?");
    world.getJob().run();
    reports.report("ABC-1", TaskStatus.IN_PROGRESS, AgentReport.PLAIN, "worked on it");
    reports.report("ABC-1", TaskStatus.IN_PROGRESS, AgentReport.QUESTION, "keep v2?");

    world.getJob().run();

    verify(world.getPanel(), times(2)).answer(anyString(), any(), anyString(), any(), anyBoolean());
  }
}
