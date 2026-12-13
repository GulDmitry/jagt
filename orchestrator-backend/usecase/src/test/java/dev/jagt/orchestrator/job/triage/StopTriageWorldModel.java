package dev.jagt.orchestrator.job.triage;

import static dev.jagt.orchestrator.job.triage.TestStopTriageBuilder.stopTriage;
import static dev.jagt.orchestrator.job.triage.TestStopTriageJobBuilder.stopTriageJob;
import static dev.jagt.orchestrator.service.TestOrchestratorPathsBuilder.orchestratorPaths;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.master.Master;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.nio.file.Path;

public record StopTriageWorldModel(
    ConfigService config, StopTriagePanel panel, OrchestratorPaths paths, StateService state) {

  public static StopTriageWorldModel of(Path root) {
    ConfigService config = mock(ConfigService.class);
    StopTriagePanel panel = mock(StopTriagePanel.class);
    StateService state = stateService().withRoot(root).build();
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .work(wb ->
                wb.stop(new TaskStop(TaskStop.Trigger.SHIPS, 5, "4 ships"))
                    .master(Master.defaults()))
            .build());
    when(config.load()).thenReturn(stopTriageJob().config());
    when(panel.read(anyString(), any(), any(), anyString())).thenReturn(stopTriage().build());
    OrchestratorPaths paths = orchestratorPaths().withRoot(root).build();
    return new StopTriageWorldModel(config, panel, paths, state);
  }
}
