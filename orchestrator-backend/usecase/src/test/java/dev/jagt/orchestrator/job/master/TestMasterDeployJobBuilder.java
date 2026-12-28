package dev.jagt.orchestrator.job.master;

import dev.jagt.orchestrator.config.review.ArbiterConfig;
import dev.jagt.orchestrator.config.review.DeployConfig;
import dev.jagt.orchestrator.config.review.ReviewingConfig;
import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.job.TestTaskTurnsBuilder;
import dev.jagt.orchestrator.service.CommandService;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.service.turn.TaskTurns;
import dev.jagt.orchestrator.service.turn.TurnMarks;
import dev.jagt.orchestrator.service.worktree.change.KeptPaths;
import dev.jagt.orchestrator.service.worktree.change.WorktreeDiffs;
import java.time.Clock;
import java.util.List;
import lombok.With;
import org.jspecify.annotations.Nullable;

@With
public record TestMasterDeployJobBuilder(
    String mode, @Nullable List<String> mine, boolean requireApproval, boolean undeployable) {

  public static TestMasterDeployJobBuilder masterDeployJob() {
    return new TestMasterDeployJobBuilder("act", List.of(), false, false);
  }

  public ConfigFile config() {
    return ConfigFile.defaults()
        .withReviewing(
            new ReviewingConfig(
                null,
                null,
                new ArbiterConfig(mode, null, null, mine, null),
                new DeployConfig(null, requireApproval)));
  }

  public MasterDeployJob build(
      ConfigService configService, MasterPress press, StateService state, Clock clock) {
    return new MasterDeployJob(configService, press, turns(state, clock), new TurnMarks(state));
  }

  public MasterDeployJob build(
      ConfigService configService,
      CommandService commands,
      WorktreeDiffs changes,
      TaskStops stops,
      StateService state,
      Clock clock) {
    return new MasterDeployJob(
        configService,
        new MasterPress(
            commands,
            new HumanPaths(new KeptPaths(configService, changes)),
            stops,
            new TurnMarks(state)),
        turns(state, clock),
        new TurnMarks(state));
  }

  private TaskTurns turns(StateService state, Clock clock) {
    return TestTaskTurnsBuilder.taskTurns()
        .withReach(_ ->
            Facts.Reach.defaults()
                .withRequireApproval(requireApproval)
                .withUndeployable(undeployable))
        .build(state, clock);
  }
}
