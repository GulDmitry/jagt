package dev.jagt.orchestrator.job;

import static dev.jagt.orchestrator.service.TestCaseDoorBuilder.caseDoor;
import static dev.jagt.orchestrator.service.TestOrchestratorPathsBuilder.orchestratorPaths;
import static dev.jagt.orchestrator.service.stop.TestTaskStopsBuilder.taskStops;

import dev.jagt.orchestrator.config.role.brief.SessionBrief;
import dev.jagt.orchestrator.flow.Checkers;
import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.service.CaseDoor;
import dev.jagt.orchestrator.service.SessionRelay;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.reach.ReachHold;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.service.session.SessionLines;
import dev.jagt.orchestrator.service.turn.StepChannels;
import dev.jagt.orchestrator.service.turn.StepDoors;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.service.turn.StepStanding;
import dev.jagt.orchestrator.service.turn.TaskTurns;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import lombok.With;

@With
public record TestStepRelayBuilder(Path root) {

  public static TestStepRelayBuilder stepRelay() {
    return new TestStepRelayBuilder(Path.of("/state"));
  }

  public StepRelay build(
      StateService state, SessionRelay sessionRelay, SessionLines lines, Clock clock) {
    return build(
        state,
        sessionRelay,
        lines,
        caseDoor()
            .withRoot(root)
            .build(state, taskStops().withRoot(root).doors(state, clock), clock),
        clock);
  }

  public StepRelay build(
      StateService state,
      SessionRelay sessionRelay,
      SessionLines lines,
      CaseDoor door,
      Clock clock) {
    return build(state, sessionRelay, lines, door, clock, new ReachLedger());
  }

  public StepRelay build(
      StateService state,
      SessionRelay sessionRelay,
      SessionLines lines,
      CaseDoor door,
      Clock clock,
      Reach reach) {
    TaskTurns turns =
        new TaskTurns(state, clock, new Checkers(new TaskChart(Composition.builtIn())));
    return new StepRelay(
        new SessionBrief(orchestratorPaths().withRoot(root).build()),
        new StepChannels(sessionRelay, lines),
        door,
        turns,
        new StepStanding(turns, new ReachHold(reach), state));
  }

  public StepDoors doors(
      StateService state, SessionRelay sessionRelay, SessionLines lines, Clock clock) {
    return new StepDoors(build(state, sessionRelay, lines, clock), standing(state, clock));
  }

  public StepStanding standing(StateService state, Clock clock) {
    return standing(state, clock, new ReachLedger());
  }

  public StepStanding standing(StateService state, Clock clock, Reach reach) {
    return new StepStanding(
        new TaskTurns(state, clock, new Checkers(new TaskChart(Composition.builtIn()))),
        new ReachHold(reach),
        state);
  }

  public static TaskState onLostHost(TaskStatus status) {
    return TaskStateBuilder.of("proj", "/wt", status)
        .repos(List.of(new TaskRepo("proj", "/wt", "https://git.example.test/team/app.git", null)))
        .build();
  }
}
