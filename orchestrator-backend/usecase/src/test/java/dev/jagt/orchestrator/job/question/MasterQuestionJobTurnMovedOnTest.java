package dev.jagt.orchestrator.job.question;

import static dev.jagt.orchestrator.job.TestMasterAnswerTaskBuilder.askingTask;
import static dev.jagt.orchestrator.job.question.TestMasterQuestionJobBuilder.masterQuestionJob;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.verdict.MasterAnswers;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Press;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.PanelAnswer;
import dev.jagt.orchestrator.service.master.PanelDecision;
import dev.jagt.orchestrator.service.turn.TaskMovedOn;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterQuestionJobTurnMovedOnTest {

  @TempDir private Path root;

  @Test
  void endsTheRunForTheRunnerAndMarksNothingUnansweredOnTaskWhoseTurnMovedOnWhileTheMasterRead() {
    StateService state = stateService().withRoot(root).build();
    PanelAnswer panel = mock(PanelAnswer.class);
    MasterAnswers answers = mock(MasterAnswers.class);
    state.putTask("ABC-1", askingTask().build());
    when(panel.answer(eq("ABC-1"), any(), anyString(), any(), anyBoolean()))
        .thenReturn(new PanelDecision("keep v2 beside v3", "", Press.NONE));
    when(answers.decided(anyString(), any(), anyString(), any(), any(), any()))
        .thenThrow(new TaskMovedOn("ABC-1"));
    MasterQuestionJob job = masterQuestionJob().build(state, panel, answers);

    assertThatThrownBy(job::run).isInstanceOf(TaskMovedOn.class);

    assertThat(state.task("ABC-1").orElseThrow().work().arbiterOrNone().unanswered()).isEmpty();
  }
}
