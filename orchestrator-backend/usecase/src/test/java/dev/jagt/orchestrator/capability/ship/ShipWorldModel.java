package dev.jagt.orchestrator.capability.ship;

import static dev.jagt.orchestrator.service.TestCaseDoorBuilder.caseDoor;
import static dev.jagt.orchestrator.service.TestRepoChangeBuilder.repoChange;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.stop.TestTaskStopsBuilder.taskStops;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.port.codehost.review.RequestNotes;
import dev.jagt.orchestrator.service.CaseDoor;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.ThreadAuthors;
import dev.jagt.orchestrator.service.delivery.ShipModes;
import dev.jagt.orchestrator.service.master.ReplyRight;
import dev.jagt.orchestrator.service.review.UnknownAuthors;
import dev.jagt.orchestrator.service.turn.StepDoors;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.service.turn.StepStanding;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.turn.Step;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public record ShipWorldModel(
    StateService state,
    ConfigService config,
    StepRelay relay,
    StepStanding standing,
    WorktreeChanges changes,
    RequestNotes notes,
    ShipService ships) {

  public static ShipWorldModel of(Path root) {
    StateService state = stateService().withRoot(root).build();
    ConfigService config = mock(ConfigService.class);
    StepRelay relay = mock(StepRelay.class);
    StepStanding standing = mock(StepStanding.class);
    WorktreeChanges changes = mock(WorktreeChanges.class);
    RequestNotes notes = mock(RequestNotes.class);
    when(config.load()).thenReturn(configured());
    when(config.project("demo"))
        .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
    when(config.project("web"))
        .thenReturn(new ProjectConfig("/web", "origin/master", "dev", List.of()));
    when(changes.snapshot(anyString(), anyString(), anyString()))
        .thenAnswer(
            call -> repoChange(call.getArgument(0, String.class)).withUntracked(true).build());
    when(relay.write(anyString(), any(Step.class), anyString(), any(SessionStanding.class)))
        .thenReturn(true);
    CaseDoor door =
        caseDoor()
            .withRoot(root)
            .build(
                state, taskStops().withRoot(root).doors(state, new FakeClock()), new FakeClock());
    ShipService ships =
        new ShipService(
            state,
            config,
            new StepDoors(relay, standing),
            new ShipReview(config, changes, _ -> Optional.empty(), new ShipModes(config)),
            new ReplyRight(door, state, new UnknownAuthors(new ThreadAuthors(state, notes))));
    return new ShipWorldModel(state, config, relay, standing, changes, notes, ships);
  }

  public ShipTasksModel tasks() {
    return new ShipTasksModel(state, relay);
  }

  public static ConfigFile configured() {
    return ConfigFile.defaults()
        .withProjects(Map.of("demo", new ProjectConfig("/repo", "origin/main", "dev", List.of())));
  }
}
