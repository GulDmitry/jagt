package dev.jagt.orchestrator.job.question;

import static dev.jagt.orchestrator.job.TestMasterAnswerTaskBuilder.askingTask;
import static dev.jagt.orchestrator.job.question.TestMasterQuestionJobBuilder.masterQuestionJob;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.verdict.Acted;
import dev.jagt.orchestrator.job.verdict.MasterAnswers;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Press;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.PanelAnswer;
import dev.jagt.orchestrator.service.master.PanelDecision;
import dev.jagt.orchestrator.service.master.PanelRefused;
import dev.jagt.orchestrator.service.turn.TurnMarks;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.observe.Writing;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterQuestionJobRefusedTwiceTest {

  @TempDir private Path root;

  @Test
  void owesUnownedStopWhereTheSecondAnswerIsRefusedToo() {
    StateService state = stateService().withRoot(root).build();
    PanelAnswer panel = mock(PanelAnswer.class);
    TaskState asking = askingTask().build();
    state.putTask("ABC-1", asking);
    ConfigFile.ArbiterConfig arbiter = masterQuestionJob().config().arbiter();
    PanelDecision deploy = new PanelDecision("deploy it", "", new Press.Move("deploy"));
    when(panel.answer("ABC-1", asking, "keep v2?", arbiter, false)).thenReturn(deploy);
    when(panel.answerAgain(
            "ABC-1", asking, "keep v2?", arbiter, new PanelRefused(false, List.of("ship"))))
        .thenReturn(deploy);
    MasterAnswers answers = mock(MasterAnswers.class);
    when(answers.decided(anyString(), any(), anyString(), any(), any(), any()))
        .thenReturn(new Acted(false, new Writing.Written()));
    when(answers.notAllowed(any(), any(), any())).thenReturn(Optional.of(List.of("ship")));
    MasterQuestionJob job = masterQuestionJob().build(state, panel, answers);

    job.run();
    job.run();

    verify(panel, times(1)).answer("ABC-1", asking, "keep v2?", arbiter, false);
    verify(panel, times(1))
        .answerAgain(
            "ABC-1", asking, "keep v2?", arbiter, new PanelRefused(false, List.of("ship")));
    TaskState left = state.task("ABC-1").orElseThrow();
    assertThat(left.standing().pendingStop())
        .extracting(TaskStop::trigger)
        .isEqualTo(TaskStop.Trigger.UNOWNED);
    assertThat(left.work().arbiterOrNone().unanswered()).isEqualTo(TurnMarks.asked(left));
  }
}
