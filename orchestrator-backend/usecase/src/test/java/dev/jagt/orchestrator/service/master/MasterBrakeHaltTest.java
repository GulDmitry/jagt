package dev.jagt.orchestrator.service.master;

import static dev.jagt.orchestrator.service.TestOrchestratorPathsBuilder.orchestratorPaths;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.port.StateEvents.StateWritten;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.StatusChange;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

class MasterBrakeHaltTest {

  @TempDir private Path root;

  @Test
  void theThirdBadEndingStopsTheOpenTasksUnowned() {
    OrchestratorPaths paths = orchestratorPaths().withRoot(root).build();
    BrakeStops stops = mock(BrakeStops.class);
    try (var context = new AnnotationConfigApplicationContext()) {
      context.registerBean(
          MasterBrake.class,
          () ->
              new MasterBrake(
                  paths.markerPaths(), new ActStrikeRecord(paths.markerPaths()), stops));
      context.refresh();

      context.publishEvent(
          new StateWritten(
              Map.of(),
              Map.of(
                  "ABC-1",
                  TaskStateBuilder.of("proj", "/wt1", TaskStatus.REVERTED)
                      .standing(sb ->
                          sb.history(
                              List.of(
                                  new StatusChange(TaskStatus.SHIPPING, 10, ActionOrigin.MASTER),
                                  new StatusChange(TaskStatus.REVERTED, 20, ActionOrigin.BOARD))))
                      .build(),
                  "ABC-2",
                  TaskStateBuilder.of("proj", "/wt2", TaskStatus.REVERTED)
                      .standing(sb ->
                          sb.history(
                              List.of(
                                  new StatusChange(TaskStatus.SHIPPING, 11, ActionOrigin.MASTER),
                                  new StatusChange(TaskStatus.REVERTED, 21, ActionOrigin.BOARD))))
                      .build(),
                  "ABC-3",
                  TaskStateBuilder.of("proj", "/wt3", TaskStatus.REVERTED)
                      .standing(sb ->
                          sb.history(
                              List.of(
                                  new StatusChange(TaskStatus.SHIPPING, 12, ActionOrigin.MASTER),
                                  new StatusChange(TaskStatus.REVERTED, 22, ActionOrigin.BOARD))))
                      .build())));
    }

    verify(stops).halted(anyString());
  }

  @Test
  void theRestoreEndsTheHaltsStops() {
    OrchestratorPaths paths = orchestratorPaths().withRoot(root).build();
    BrakeStops stops = mock(BrakeStops.class);

    new MasterBrake(paths.markerPaths(), new ActStrikeRecord(paths.markerPaths()), stops).restore();

    verify(stops).restored();
  }
}
