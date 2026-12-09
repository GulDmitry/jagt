package dev.jagt.orchestrator.job.checker;

import static dev.jagt.orchestrator.job.TestTaskTurnsBuilder.taskTurns;
import static dev.jagt.orchestrator.job.checker.TestTurnHolderBuilder.turnHolder;
import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.role.RoleDefinitions;
import dev.jagt.orchestrator.job.checker.workspace.CheckerWorkspace;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.assistant.CheckerReader;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.turn.TaskTurns;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.acceptance.AcceptanceVerdict;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.turn.Turn;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeJobFaults;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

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

  private static final TaskState DEPLOYED =
      aliasedTask("proj", "/wt", TaskStatus.DEPLOYED)
          .build()
          .withWork(w ->
              w.withDeployment(
                  new Deployment(
                      1,
                      List.of(Deployment.Target.of("proj", "dev").withMerge("0123456789abcdef")),
                      1,
                      "digest")));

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
            mock(CheckerWorkspace.class),
            new FakeJobFaults())
        .check("ABC-42", AcceptanceVerdict.ACCEPT, "digest", RUN);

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

    Answer<AcceptanceVerdict> answer =
        new CheckerReads(
                reader,
                taskTurns().build(state, new FakeClock()),
                flows,
                mock(CheckerWorkspace.class),
                new FakeJobFaults())
            .check("ABC-42", AcceptanceVerdict.ACCEPT, "digest", RUN);

    assertThat(answer.facts()).contains(withFlows);
  }

  @Test
  void theWorkspaceIsOfferedOnceTheReadAnswered(@TempDir Path root) {
    StateService state = stateService().withRoot(root).build();
    state.putTask("ABC-42", DEPLOYED);
    AcceptanceVerdict read = AcceptanceVerdict.failed("proj@0123", "");
    CheckerReader reader = mock(CheckerReader.class);
    when(reader.read(any())).thenReturn(new Answer<>(Optional.of(read), TokenUsage.NONE));
    CheckerFlows flows = mock(CheckerFlows.class);
    when(flows.run(any(), any(), any())).thenReturn(read);
    CheckerWorkspace workspace = mock(CheckerWorkspace.class);

    new CheckerReads(
            reader,
            taskTurns().build(state, new FakeClock()),
            flows,
            workspace,
            new FakeJobFaults())
        .check("ABC-42", AcceptanceVerdict.ACCEPT, "digest", RUN);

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
            reader,
            taskTurns().build(state, new FakeClock()),
            mock(CheckerFlows.class),
            workspace,
            new FakeJobFaults())
        .check("ABC-42", AcceptanceVerdict.ACCEPT, "digest", RUN);

    verifyNoInteractions(workspace);
  }

  @Test
  void declineClosesTheTurnItOpened() {
    CheckerReader reader = mock(CheckerReader.class);
    when(reader.reconsider(any())).thenReturn(new Answer<>(Optional.empty(), TokenUsage.NONE));
    TaskTurns turns = mock(TaskTurns.class);

    new CheckerReads(
            reader,
            turns,
            mock(CheckerFlows.class),
            mock(CheckerWorkspace.class),
            new FakeJobFaults())
        .decline("ABC-42", "decline", "digest", RUN);

    verify(turns).closed("ABC-42", "acceptance", "decline", "digest");
  }

  @Test
  void readThatFailedIsReportedAsItsJobsFailure() {
    CheckerReader reader = mock(CheckerReader.class);
    when(reader.read(any())).thenReturn(Answer.failed(TokenUsage.NONE, "claude exited 1"));
    FakeJobFaults faults = new FakeJobFaults();

    new CheckerReads(
            reader,
            mock(TaskTurns.class),
            mock(CheckerFlows.class),
            mock(CheckerWorkspace.class),
            faults)
        .check("ABC-42", AcceptanceVerdict.ACCEPT, "digest", RUN);

    assertThat(faults.causes()).containsExactly("claude exited 1");
  }
}
