package dev.jagt.orchestrator.service.plan;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.NewTaskWorktrees;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.task.TaskArtifacts;
import dev.jagt.orchestrator.service.worktree.RetiredWorktrees;
import java.nio.file.Path;

record PlanPlacementWorldModel(
    NewTaskWorktrees worktrees,
    RetiredWorktrees retired,
    StateService state,
    PlanPlacement placement) {

  static PlanPlacementWorldModel of(Path root) {
    ConfigService config = mock(ConfigService.class);
    when(config.load()).thenReturn(ConfigFile.defaults());
    NewTaskWorktrees worktrees = mock(NewTaskWorktrees.class);
    RetiredWorktrees retired = mock(RetiredWorktrees.class);
    StateService state = stateService().withRoot(root).build();
    return new PlanPlacementWorldModel(
        worktrees,
        retired,
        state,
        new PlanPlacement(state, new TaskArtifacts(state), config, worktrees, retired));
  }
}
