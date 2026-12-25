package dev.jagt.orchestrator.service.round;

import static dev.jagt.orchestrator.job.TestStepRelayBuilder.stepRelay;
import static dev.jagt.orchestrator.service.TestCaseDoorBuilder.caseDoor;
import static dev.jagt.orchestrator.service.round.TestSessionBriefsBuilder.sessionBriefs;
import static dev.jagt.orchestrator.service.stop.TestTaskStopsBuilder.taskStops;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.ThreadAuthors;
import dev.jagt.orchestrator.service.relay.SessionRelay;
import dev.jagt.orchestrator.service.stop.RoundVerdicts;
import dev.jagt.orchestrator.service.stop.StopDoors;
import java.nio.file.Path;
import java.time.Clock;
import lombok.With;

@With
public record TestRoundRelayBuilder(Path root) {

  public static TestRoundRelayBuilder roundRelay() {
    return new TestRoundRelayBuilder(Path.of("/state"));
  }

  public RoundRelay build(
      StateService state, SessionRelay sessions, ThreadAuthors authors, Clock clock) {
    StopDoors stops = taskStops().withRoot(root).doors(state, clock);
    return assembled(state, sessions, authors, clock, stops, stops);
  }

  public RoundRelay build(
      StateService state,
      SessionRelay sessions,
      ThreadAuthors authors,
      Clock clock,
      RoundVerdicts verdicts) {
    return assembled(
        state,
        sessions,
        authors,
        clock,
        taskStops().withRoot(root).doors(state, clock, verdicts),
        taskStops().withRoot(root).doors(state, clock));
  }

  private RoundRelay assembled(
      StateService state,
      SessionRelay sessions,
      ThreadAuthors authors,
      Clock clock,
      StopDoors relayStops,
      StopDoors doorStops) {
    return new RoundRelay(
        relayStops,
        stepRelay().withRoot(root).doors(state, sessions, (_, _) -> "", clock),
        caseDoor().withRoot(root).build(state, doorStops, clock),
        sessionBriefs().withRoot(root).build(),
        authors);
  }
}
