package dev.jagt.orchestrator.job.conflict;

import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.flow.Checkers;
import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.job.deploy.DeployConflicts.WaitingConflict;
import dev.jagt.orchestrator.service.AgentSessions;
import dev.jagt.orchestrator.service.CommandService;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.presence.DowntimeRecord;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.service.turn.StepDoors;
import dev.jagt.orchestrator.service.turn.TaskTurns;
import dev.jagt.orchestrator.task.deploy.Conflict.Progress;
import java.nio.file.Path;
import java.time.Clock;

/** The hand-off of a waiting deploy conflict, which no one outside its package can build. */
public final class ConflictWatchModel {

  private final StepDoors steps;
  private final ConflictHandOff handOff;

  public ConflictWatchModel(
      StateService state,
      ConfigService config,
      Clock clock,
      StepDoors steps,
      AgentSessions sessions,
      CommandService commands,
      TaskStops stops) {
    this.steps = steps;
    this.handOff =
        new ConflictHandOff(
            steps.standing(),
            new ConflictHandover(sessions, steps.relay()),
            new ConflictStall(
                state,
                config,
                clock,
                new TaskTurns(
                    state,
                    clock,
                    new Checkers(new TaskChart(Composition.builtIn())),
                    _ -> Facts.Reach.defaults()),
                mock(DowntimeRecord.class)),
            new ConflictFinish(commands, stops, state, clock));
  }

  public void waits(String taskId, Path worktree, Progress progress) {
    handOff.handle(
        taskId,
        new WaitingConflict(
            worktree, false, progress, null, false, steps.standing().standing(taskId)));
  }
}
