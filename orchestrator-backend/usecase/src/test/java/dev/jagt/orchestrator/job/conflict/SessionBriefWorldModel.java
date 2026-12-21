package dev.jagt.orchestrator.job.conflict;

import static dev.jagt.orchestrator.job.TestRolesRootBuilder.rolesRoot;
import static dev.jagt.orchestrator.job.TestStepRelayBuilder.stepRelay;
import static dev.jagt.orchestrator.service.TestCaseDoorBuilder.caseDoor;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.stop.TestTaskStopsBuilder.taskStops;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.capability.ship.ShipService;
import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.config.role.RoleDefinition;
import dev.jagt.orchestrator.port.codehost.review.RequestNotes;
import dev.jagt.orchestrator.service.AgentSessions;
import dev.jagt.orchestrator.service.CaseDoor;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.SessionRelay;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.ThreadAuthors;
import dev.jagt.orchestrator.service.master.ReplyRight;
import dev.jagt.orchestrator.service.review.UnknownAuthors;
import dev.jagt.orchestrator.service.role.RoleSettings;
import dev.jagt.orchestrator.service.scenario.TicketScenarios;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeHost;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class SessionBriefWorldModel {

  private final Path root;
  private final TicketScenarios scenarios =
      new TicketScenarios(
          new RoleSettings(
              RoleDefinition.absent("acceptance"),
              mock(ConfigService.class),
              new OrchestratorPaths(OrchestratorProperties.defaults(), FakeHost.machine())));
  private final AgentSessions sessions = mock(AgentSessions.class);
  private final SessionRelay sessionRelay = mock(SessionRelay.class);
  private final StateService state;
  private final CaseDoor door;

  public SessionBriefWorldModel(Path root) {
    this.root = root;
    try {
      rolesRoot().withRoot(root).build();
      Files.copy(
          Path.of("../../roles/session/brief.md.dist"),
          root.resolve("roles/session/brief.md.dist"));
    } catch (IOException failure) {
      throw new UncheckedIOException("cannot prepare the session brief under " + root, failure);
    }
    state = stateService().withRoot(root).build();
    door =
        caseDoor()
            .withRoot(root)
            .build(
                state, taskStops().withRoot(root).doors(state, new FakeClock()), new FakeClock());
  }

  public ConflictHandover handover() {
    return new ConflictHandover(sessions, relay());
  }

  public ShipService ships(ConfigService config, WorktreeChanges changes) {
    return new ShipService(
        state,
        config,
        stepRelay().withRoot(root).doors(state, sessionRelay, (_, _) -> "said", new FakeClock()),
        changes,
        new ReplyRight(
            door, state, new UnknownAuthors(new ThreadAuthors(state, mock(RequestNotes.class)))));
  }

  public TicketScenarios scenarios() {
    return scenarios;
  }

  public SessionRelay sessionRelay() {
    return sessionRelay;
  }

  public StateService state() {
    return state;
  }

  private StepRelay relay() {
    return stepRelay().withRoot(root).build(state, sessionRelay, (_, _) -> "said", new FakeClock());
  }
}
