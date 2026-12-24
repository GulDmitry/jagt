package dev.jagt.orchestrator.job.master;

import static dev.jagt.orchestrator.job.master.TestHumanPathsBuilder.humanPaths;

import dev.jagt.orchestrator.service.CommandService;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.service.turn.TurnMarks;
import dev.jagt.orchestrator.service.worktree.change.KeptPaths;

public record TestMasterPressBuilder() {

  public static TestMasterPressBuilder masterPress() {
    return new TestMasterPressBuilder();
  }

  MasterPress build(CommandService commands, KeptPaths kept, TaskStops stops, TurnMarks marks) {
    return new MasterPress(commands, humanPaths().build(kept), stops, marks);
  }
}
