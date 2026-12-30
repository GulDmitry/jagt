package dev.jagt.orchestrator.job.checker;

import static dev.jagt.orchestrator.job.TestTaskTurnsBuilder.taskTurns;
import static dev.jagt.orchestrator.job.checker.TestDeployedTaskBuilder.deployedTask;
import static dev.jagt.orchestrator.job.checker.TestTurnHolderBuilder.turnHolder;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.role.RoleDefinitions;
import dev.jagt.orchestrator.job.checker.CheckerReads.CheckedVerdict;
import dev.jagt.orchestrator.job.checker.workspace.CheckerWorkspace;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.assistant.CheckerReader;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.turn.TaskTurns;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.acceptance.AcceptanceVerdict;
import dev.jagt.orchestrator.task.turn.Turn;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;

class CheckerReadsTest {

  private static final CheckerReader.Run RUN =
      new CheckerReader.Run(
          "",
          "",
          Path.of("/wt"),
          "proj@0123",
          "",
          new CheckerReader.Reach(List.of(), List.of(), Optional.empty()),
          RoleDefinitions.fromFile(Path.of("../../roles/acceptance/role.yml.dist"))
              .replies()
              .answer()
              .json(),
          "acceptance");

  private static final TaskState DEPLOYED = deployedTask().build();

  @Test
  void acceptanceHoldsTheTurnWhileItReadsAndNobodyHoldsItOnceItAnswered(@TempDir Path root) {
    StateService state = stateService().withRoot(root).build();
    state.putTask("ABC-42", DEPLOYED);
    List<Turn.Holder> whileReading = new ArrayList<>();
    CheckerReader reader = mock(CheckerReader.class);
    when(reader.read(any()))
        .thenAnswer(_ -> {
          TaskState task = state.task("ABC-42").orElseThrow();
          whileReading.add(turnHolder().of(task));
          return new Answer<>(Optional.empty(), TokenUsage.NONE);
        });

    new CheckerReads(
            reader,
            taskTurns().build(state, new FakeClock()),
            mock(CheckerFlows.class),
            mock(CheckerWorkspace.class))
        .check("ABC-42", AcceptanceVerdict.ACCEPT, "digest", RUN, 0);

    TaskState after = state.task("ABC-42").orElseThrow();
    assertThat(whileReading).containsExactly(new Turn.Holder.Role("acceptance"));
    assertThat(turnHolder().of(after)).isEqualTo(Turn.Holder.Fixed.NOBODY);
  }

  @Test
  void flowsTheReadNamesRunAndTheirRowsJoinTheVerdict(@TempDir Path root) {
    StateService state = stateService().withRoot(root).build();
    state.putTask("ABC-42", DEPLOYED);
    AcceptanceVerdict read =
        new AcceptanceVerdict(
            "proj@0123",
            "",
            List.of(),
            "",
            "",
            new AcceptanceVerdict.Flows(
                List.of(new AcceptanceVerdict.Flows.Flow("AC-1", "")), "https://alpha.test"));
    AcceptanceVerdict withFlows =
        new AcceptanceVerdict(
            "proj@0123",
            "",
            List.of(new AcceptanceVerdict.Row("AC-1", AcceptanceVerdict.Status.NOT_MET, "failed")),
            "",
            "",
            AcceptanceVerdict.Flows.none());
    CheckerReader reader = mock(CheckerReader.class);
    when(reader.read(any())).thenReturn(new Answer<>(Optional.of(read), TokenUsage.NONE));
    CheckerFlows flows = mock(CheckerFlows.class);
    when(flows.run(read, Path.of("/wt"), read.flows())).thenReturn(withFlows);

    CheckedVerdict checked =
        new CheckerReads(
                reader,
                taskTurns().build(state, new FakeClock()),
                flows,
                mock(CheckerWorkspace.class))
            .check("ABC-42", AcceptanceVerdict.ACCEPT, "digest", RUN, 0);

    assertThat(checked.answer().facts()).contains(withFlows);
  }

  @Test
  void theWorkspaceIsOfferedOnceTheReadAnsweredAndTheCauseItFailedWithIsReturned(
      @TempDir Path root) {
    StateService state = stateService().withRoot(root).build();
    state.putTask("ABC-42", DEPLOYED);
    AcceptanceVerdict read = AcceptanceVerdict.failed("proj@0123", "");
    CheckerReader reader = mock(CheckerReader.class);
    when(reader.read(any())).thenReturn(new Answer<>(Optional.of(read), TokenUsage.NONE));
    CheckerFlows flows = mock(CheckerFlows.class);
    when(flows.run(any(), any(), any())).thenReturn(read);
    CheckerWorkspace workspace = mock(CheckerWorkspace.class);
    when(workspace.offer("ABC-42")).thenReturn(Optional.of("host down"));

    CheckedVerdict checked =
        new CheckerReads(reader, taskTurns().build(state, new FakeClock()), flows, workspace)
            .check("ABC-42", AcceptanceVerdict.ACCEPT, "digest", RUN, 0);

    assertThat(checked.workspaceFailure()).isEqualTo("host down");
    verify(workspace).offer("ABC-42");
  }

  @Test
  void theWorkspaceIsNotOfferedWhenTheReadAnsweredNothing(@TempDir Path root) {
    StateService state = stateService().withRoot(root).build();
    state.putTask("ABC-42", DEPLOYED);
    CheckerReader reader = mock(CheckerReader.class);
    when(reader.read(any())).thenReturn(new Answer<>(Optional.empty(), TokenUsage.NONE));
    CheckerWorkspace workspace = mock(CheckerWorkspace.class);

    new CheckerReads(
            reader, taskTurns().build(state, new FakeClock()), mock(CheckerFlows.class), workspace)
        .check("ABC-42", AcceptanceVerdict.ACCEPT, "digest", RUN, 0);

    verifyNoInteractions(workspace);
  }

  @Test
  void readWithFewerRowsThanCriteriaIsAskedAgainWithTheCorrection(@TempDir Path root) {
    StateService state = stateService().withRoot(root).build();
    state.putTask("ABC-42", DEPLOYED);
    AcceptanceVerdict one =
        new AcceptanceVerdict(
            "proj@0123",
            "",
            List.of(new AcceptanceVerdict.Row("a", AcceptanceVerdict.Status.MET, "")),
            "",
            "",
            AcceptanceVerdict.Flows.none());
    AcceptanceVerdict three =
        new AcceptanceVerdict(
            "proj@0123",
            "",
            List.of(
                new AcceptanceVerdict.Row("a", AcceptanceVerdict.Status.MET, ""),
                new AcceptanceVerdict.Row("b", AcceptanceVerdict.Status.MET, ""),
                new AcceptanceVerdict.Row("c", AcceptanceVerdict.Status.NOT_MET, "")),
            "",
            "",
            AcceptanceVerdict.Flows.none());
    CheckerReader reader = mock(CheckerReader.class);
    when(reader.read(any()))
        .thenReturn(new Answer<>(Optional.of(one), TokenUsage.NONE))
        .thenReturn(new Answer<>(Optional.of(three), TokenUsage.NONE));
    CheckerFlows flows = mock(CheckerFlows.class);
    when(flows.run(any(), any(), any())).thenAnswer(call -> call.getArgument(0));

    CheckedVerdict checked =
        new CheckerReads(
                reader,
                taskTurns().build(state, new FakeClock()),
                flows,
                mock(CheckerWorkspace.class))
            .check("ABC-42", AcceptanceVerdict.ACCEPT, "digest", RUN, 3);

    ArgumentCaptor<CheckerReader.Run> runs = ArgumentCaptor.forClass(CheckerReader.Run.class);
    verify(reader, times(2)).read(runs.capture());
    assertThat(runs.getAllValues().get(1).prompt()).contains("one row per criterion");
    assertThat(checked.answer().facts()).contains(three);
  }

  @Test
  void declineClosesTheTurnItOpened() {
    CheckerReader reader = mock(CheckerReader.class);
    when(reader.reconsider(any())).thenReturn(new Answer<>(Optional.empty(), TokenUsage.NONE));
    TaskTurns turns = mock(TaskTurns.class);

    new CheckerReads(reader, turns, mock(CheckerFlows.class), mock(CheckerWorkspace.class))
        .decline("ABC-42", "decline", "digest", RUN);

    verify(turns).closed("ABC-42", "acceptance", "decline", "digest");
  }

  @Test
  void readThatFailedKeepsItsCauseInTheAnswerForTheJob() {
    CheckerReader reader = mock(CheckerReader.class);
    when(reader.read(any())).thenReturn(Answer.failed(TokenUsage.NONE, "claude exited 1"));

    Answer<AcceptanceVerdict> answer =
        new CheckerReads(
                reader,
                mock(TaskTurns.class),
                mock(CheckerFlows.class),
                mock(CheckerWorkspace.class))
            .check("ABC-42", AcceptanceVerdict.ACCEPT, "digest", RUN, 0)
            .answer();

    assertThat(answer.failure()).isEqualTo("claude exited 1");
  }
}
