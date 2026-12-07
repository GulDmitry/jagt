package dev.jagt.orchestrator.job.master;

import dev.jagt.orchestrator.flow.Checkers;
import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.service.CommandService;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.DeployConfig;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.service.turn.TaskTurns;
import dev.jagt.orchestrator.service.turn.TurnMarks;
import dev.jagt.orchestrator.service.worktree.change.WorktreeDiffs;
import java.time.Clock;
import java.util.List;
import lombok.With;
import org.jspecify.annotations.Nullable;

@With
public record TestMasterDeployJobBuilder(
    String mode, @Nullable List<String> mine, boolean requireApproval) {

  public static TestMasterDeployJobBuilder masterDeployJob() {
    return new TestMasterDeployJobBuilder("act", List.of(), false);
  }

  public ConfigFile config() {
    return ConfigFile.defaults()
        .withReviewing(
            new ConfigFile.Reviewing(
                null,
                null,
                new ConfigFile.ArbiterConfig(mode, null, null, mine, null),
                new DeployConfig(null, requireApproval)));
  }

  public MasterDeployJob build(
      ConfigService configService, MasterPress press, StateService state, Clock clock) {
    return new MasterDeployJob(
        configService,
        press,
        new TaskTurns(state, clock, new Checkers(new TaskChart(Composition.builtIn()))),
        new TurnMarks(state));
  }

  public MasterDeployJob build(
      ConfigService configService,
      CommandService commands,
      WorktreeDiffs changes,
      TaskStops stops,
      StateService state,
      Clock clock) {
    TaskTurns turns =
        new TaskTurns(state, clock, new Checkers(new TaskChart(Composition.builtIn())));
    return new MasterDeployJob(
        configService,
        new MasterPress(
            commands, new HumanPaths(configService, changes), stops, new TurnMarks(state)),
        turns,
        new TurnMarks(state));
  }
}
