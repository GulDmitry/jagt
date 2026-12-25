package dev.jagt.orchestrator.service.repo;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.SessionScreens;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.relay.SessionRelay;
import dev.jagt.orchestrator.service.worktree.RetiredWorktrees;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.GitTrust;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RepoDepartureCleanupTest {

  @TempDir private Path root;

  private final SessionRelay relay = mock(SessionRelay.class);
  private final SessionScreens screens = mock(SessionScreens.class);
  private final RetiredWorktrees worktrees = mock(RetiredWorktrees.class);
  private final ConfigService config = mock(ConfigService.class);
  private final TaskRepo web =
      new TaskRepo("web", "/web-wt", "git@host:g/web.git", "http://mr/web");
  private RepoDeparture departure;
  private StateService state;

  @BeforeEach
  void leavesFromAnEmptyState() {
    state = stateService().withRoot(root).build();
    departure =
        new RepoDeparture(
            config, worktrees, new DepartureSession(screens, relay), state, new FakeClock());
  }

  @Test
  void takesTheTrustedGitEntriesOnlyTheLeavingRepositoryHoldsWithIt() {
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of(null, null, TaskStatus.REVIEWED)
            .repos(List.of(TaskRepo.of("api", "/api-wt"), web))
            .gate(gb ->
                gb.gitTrust(
                    GitTrust.of(
                        Map.of(
                            "core.bare in /api/.git/config",
                            "a1",
                            "core.bare in /web/.git/config",
                            "b2"))))
            .build());
    when(config.load()).thenReturn(ConfigFile.defaults());
    when(worktrees.trustedOnlyBy(eq("ABC-42"), any(), eq(web)))
        .thenReturn(Set.of("core.bare in /web/.git/config"));

    departure.leave("ABC-42", web, "its request was closed on the host");

    assertThat(
            java.util.Objects.requireNonNull(state.task("ABC-42").orElseThrow().gate().gitTrust())
                .recorded())
        .containsOnlyKeys("core.bare in /api/.git/config");
  }

  @Test
  void removesTheCheckoutOfRepositoryThatLeftTheTask() {
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of(null, null, TaskStatus.REVIEWED)
            .repos(List.of(TaskRepo.of("api", "/api-wt"), web))
            .build());
    Map<String, ProjectConfig> projects =
        Map.of("web", new ProjectConfig("/srv/web", "origin/main", "dev", List.of()));
    when(config.load()).thenReturn(ConfigFile.defaults().withProjects(projects));

    departure.leave("ABC-42", web, "its request was closed on the host");

    verify(worktrees).remove("ABC-42", List.of(web), projects);
  }

  @Test
  void tellsTheSessionWhichRepositoryLeftAndWhy() {
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of(null, null, TaskStatus.REVIEWED)
            .repos(List.of(TaskRepo.of("api", "/api-wt"), web))
            .build());
    when(config.load()).thenReturn(ConfigFile.defaults());

    departure.leave("ABC-42", web, "its request was closed on the host");

    verify(relay).relayUnder(eq("ABC-42"), contains("web"));
    verify(relay).relayUnder(eq("ABC-42"), contains("its request was closed on the host"));
  }

  @Test
  void stillTellsTheSessionWhereTheCheckoutCouldNotBeRemoved() {
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of(null, null, TaskStatus.REVIEWED)
            .repos(List.of(TaskRepo.of("api", "/api-wt"), web))
            .build());
    when(config.load()).thenReturn(ConfigFile.defaults());
    doThrow(new PortFailure("busy")).when(worktrees).remove(any(), any(), any());

    departure.leave("ABC-42", web, "its request was closed on the host");

    verify(relay).relayUnder(eq("ABC-42"), contains("web"));
  }
}
