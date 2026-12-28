package dev.jagt.orchestrator.job.question;

import static dev.jagt.orchestrator.job.TestMasterAnswerTaskBuilder.askingTask;
import static dev.jagt.orchestrator.job.question.TestMasterQuestionJobBuilder.masterQuestionJob;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.job.verdict.Acted;
import dev.jagt.orchestrator.job.verdict.MasterAnswers;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Press;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.PanelAnswer;
import dev.jagt.orchestrator.service.master.PanelDecision;
import dev.jagt.orchestrator.task.observe.Writing;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterQuestionJobWritingTest {

  @TempDir private Path root;

  private MasterAnswers answers;
  private MasterQuestionJob job;

  @BeforeEach
  void setUp() {
    StateService state = stateService().withRoot(root).build();
    PanelAnswer panel = mock(PanelAnswer.class);
    answers = mock(MasterAnswers.class);
    job = masterQuestionJob().build(state, panel, answers);
    state.putTask("ABC-1", askingTask().build());
    when(panel.answer(eq("ABC-1"), any(), anyString(), any(), anyBoolean()))
        .thenReturn(new PanelDecision("keep v2 beside v3", "", Press.NONE));
  }

  @Test
  @Tag("scenario:unattended-work/a-task-moved-on-while-a-job-read-it")
  void endsGoneWhereTheAnswerWasKeptForTheWorktreeDoneRemoved() {
    when(answers.decided(anyString(), any(), anyString(), any(), any(), any()))
        .thenReturn(new Acted(true, new Writing.Gone("/removed")));

    JobOutcome outcome = job.run();

    assertThat(outcome).isEqualTo(JobOutcome.gone("/removed"));
  }

  @Test
  @Tag("scenario:unattended-work/a-job-handles-a-failure-itself")
  void endsFaultedWhereTheAnswerCouldNotBeKept() {
    when(answers.decided(anyString(), any(), anyString(), any(), any(), any()))
        .thenReturn(new Acted(true, new Writing.Unwritten("disk full")));

    JobOutcome outcome = job.run();

    assertThat(outcome).isEqualTo(JobOutcome.faulted("disk full"));
  }
}
