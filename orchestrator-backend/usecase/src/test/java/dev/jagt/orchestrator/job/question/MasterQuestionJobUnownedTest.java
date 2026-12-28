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

import dev.jagt.orchestrator.job.verdict.MasterAnswers;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.PanelAnswer;
import dev.jagt.orchestrator.service.master.PanelUndecided;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterQuestionJobUnownedTest {

  @TempDir private Path root;

  @Test
  void owesUnownedStopNamingTheAnswerRightWhereTheMasterCannotDecide() {
    StateService state = stateService().withRoot(root).build();
    PanelAnswer panel = mock(PanelAnswer.class);
    when(panel.answer(eq("ABC-42"), any(), anyString(), any(), anyBoolean()))
        .thenReturn(new PanelUndecided("only the human's fact settles it"));
    state.putTask("ABC-42", askingTask().build());

    masterQuestionJob().build(state, panel, mock(MasterAnswers.class)).run();

    TaskStop stop = state.task("ABC-42").orElseThrow().standing().pendingStop();
    assertThat(stop).isNotNull();
    assertThat(stop.trigger()).isEqualTo(TaskStop.Trigger.UNOWNED);
    assertThat(stop.evidence()).contains("roles.master.mine keeps no answer");
  }

  @Test
  void endsTheUnownedStopOnceMineKeepsTheAnswer() {
    StateService state = stateService().withRoot(root).build();
    state.putTask(
        "ABC-42",
        askingTask()
            .build()
            .withWork(w ->
                w.withStop(
                    new TaskStop(
                        TaskStop.Trigger.UNOWNED,
                        1L,
                        "roles.master.mine keeps no answer: undecided"))));

    masterQuestionJob()
        .withMine(List.of("answer"))
        .build(state, mock(PanelAnswer.class), mock(MasterAnswers.class))
        .run();

    assertThat(state.task("ABC-42").orElseThrow().work().stopped()).isFalse();
  }

  @Test
  void keepsAnUnownedLiftOnceMineKeepsOnlyTheAnswer() {
    StateService state = stateService().withRoot(root).build();
    state.putTask(
        "ABC-42",
        askingTask()
            .build()
            .withWork(w ->
                w.withStop(
                    new TaskStop(
                        TaskStop.Trigger.UNOWNED,
                        1L,
                        "roles.master.mine keeps no lift: the Master left the stop"))));

    masterQuestionJob()
        .withMine(List.of("answer"))
        .build(state, mock(PanelAnswer.class), mock(MasterAnswers.class))
        .run();

    assertThat(state.task("ABC-42").orElseThrow().work().stopped()).isTrue();
  }

  @Test
  void keepsAnotherStopOnceMineKeepsTheAnswer() {
    StateService state = stateService().withRoot(root).build();
    state.putTask(
        "ABC-42",
        askingTask()
            .build()
            .withWork(w -> w.withStop(new TaskStop(TaskStop.Trigger.ROUNDS, 1L, "same round"))));

    masterQuestionJob()
        .withMine(List.of("answer"))
        .build(state, mock(PanelAnswer.class), mock(MasterAnswers.class))
        .run();

    assertThat(state.task("ABC-42").orElseThrow().work().stopped()).isTrue();
  }
}
