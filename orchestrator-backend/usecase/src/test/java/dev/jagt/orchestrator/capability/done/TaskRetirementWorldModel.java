package dev.jagt.orchestrator.capability.done;

import dev.jagt.orchestrator.capability.session.TaskViewer;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.port.worktree.LineChange;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.assistant.KeptTicketTexts;
import dev.jagt.orchestrator.service.plan.PlanBaseline;
import dev.jagt.orchestrator.service.task.TaskArtifacts;
import dev.jagt.orchestrator.service.worktree.RetiredWorktrees;

public record TaskRetirementWorldModel() {

  public static TaskRetirementWorldModel taskRetirement() {
    return new TaskRetirementWorldModel();
  }

  public TaskRetirement build(
      StateService state,
      ConfigService config,
      RetiredWorktrees worktrees,
      TaskViewer viewer,
      OrchestratorPaths paths) {
    return new TaskRetirement(
        state,
        config,
        worktrees,
        viewer,
        new KeptTaskFiles(
            new KeptTicketTexts(paths),
            new PlanBaseline(paths, new TaskArtifacts(state), (_, _) -> LineChange.none()),
            paths));
  }
}
