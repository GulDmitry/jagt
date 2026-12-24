package dev.jagt.orchestrator.job.master;

import static dev.jagt.orchestrator.job.master.TestMasterPressBuilder.masterPress;

import dev.jagt.orchestrator.service.CommandService;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.service.turn.TurnMarks;
import dev.jagt.orchestrator.service.worktree.change.KeptPaths;

public record TestMasterRepoJobBuilder() {

  public static TestMasterRepoJobBuilder masterRepoJob() {
    return new TestMasterRepoJobBuilder();
  }

  public MasterRepoJob build(
      StateService state,
      ConfigService config,
      CommandService commands,
      KeptPaths kept,
      TaskStops stops,
      TurnMarks marks) {
    return new MasterRepoJob(
        state, config, masterPress().build(commands, kept, stops, marks), marks);
  }
}
