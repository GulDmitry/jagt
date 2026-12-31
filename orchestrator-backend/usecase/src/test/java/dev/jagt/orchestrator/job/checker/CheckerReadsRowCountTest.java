package dev.jagt.orchestrator.job.checker;

import static dev.jagt.orchestrator.job.TestTaskTurnsBuilder.taskTurns;
import static dev.jagt.orchestrator.job.checker.TestCheckerRunBuilder.checkerRun;
import static dev.jagt.orchestrator.job.checker.TestDeployedTaskBuilder.deployedTask;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.checker.CheckerReads.CheckedVerdict;
import dev.jagt.orchestrator.job.checker.rows.CheckerFlows;
import dev.jagt.orchestrator.job.checker.workspace.CheckerWorkspace;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.assistant.CheckerReader;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.acceptance.AcceptanceVerdict;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;

class CheckerReadsRowCountTest {

  private static final CheckerReader.Run RUN = checkerRun().build();

  @Test
  void readWithFewerRowsThanCriteriaIsAskedAgainWithTheCorrection(@TempDir Path root) {
    StateService state = stateService().withRoot(root).build();
    state.putTask("ABC-42", deployedTask().build());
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
}
