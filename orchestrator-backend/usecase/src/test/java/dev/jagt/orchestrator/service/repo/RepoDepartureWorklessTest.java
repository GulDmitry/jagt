package dev.jagt.orchestrator.service.repo;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.port.terminal.WindowsUnreadable;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.SessionScreens;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.relay.SessionRelay;
import dev.jagt.orchestrator.service.worktree.RetiredWorktrees;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RepoDepartureWorklessTest {

  @TempDir private Path root;

  private final SessionScreens screens = mock(SessionScreens.class);
  private final ConfigService config = mock(ConfigService.class);
  private final RetiredWorktrees worktrees = mock(RetiredWorktrees.class);
  private final TaskRepo web =
      new TaskRepo("web", "/web-wt", "git@host:g/web.git", "http://mr/web");
  private RepoDeparture departure;
  private StateService state;

  @BeforeEach
  void startsAmongTasksWithNoDepartedRepository() {
    state = stateService().withRoot(root).build();
    departure =
        new RepoDeparture(
            config,
            worktrees,
            new DepartureSession(screens, mock(SessionRelay.class)),
            state,
            new FakeClock());
  }

  @Test
  void takesThePrimaryRepositoryHoldingNoWorkOutOfTaskHoldingOthersAndMovesTheHome() {
    TaskRepo primary = TaskRepo.of("api", "/api-wt");
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of(null, null, TaskStatus.REVIEWED).repos(List.of(primary, web)).build());
    when(config.load()).thenReturn(ConfigFile.defaults());
    when(screens.windowState("ABC-42")).thenReturn(WindowScreen.WindowState.DEAD_SHELL);

    boolean left = departure.leaveWorkless("ABC-42", primary, "it holds no work");

    assertThat(left).isTrue();
    assertThat(state.task("ABC-42").orElseThrow().placement().worktreePath()).isEqualTo("/web-wt");
    verify(worktrees).remove(eq("ABC-42"), eq(List.of(primary)), any());
  }

  @Test
  void keepsThePrimaryRepositoryWhileAnAgentRunsInIt() {
    TaskRepo primary = TaskRepo.of("api", "/api-wt");
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of(null, null, TaskStatus.REVIEWED).repos(List.of(primary, web)).build());
    when(screens.windowState("ABC-42")).thenReturn(WindowScreen.WindowState.AGENT_RUNNING);

    boolean left = departure.leaveWorkless("ABC-42", primary, "it holds no work");

    assertThat(left).isFalse();
    assertThat(state.task("ABC-42").orElseThrow().placement().projects())
        .containsExactly("api", "web");
    verifyNoInteractions(worktrees);
  }

  @Test
  void yieldsThePrimaryPlaceToTheRepositoryHoldingRequestWhereNoAgentRuns() {
    TaskRepo primary = TaskRepo.of("api", "/api-wt");
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of(null, null, TaskStatus.REVIEWED).repos(List.of(primary, web)).build());
    when(screens.windowState("ABC-42")).thenReturn(WindowScreen.WindowState.DEAD_SHELL);

    departure.yieldPrimary("ABC-42");

    assertThat(state.task("ABC-42").orElseThrow().placement().projects())
        .containsExactly("web", "api");
  }

  @Test
  void keepsThePrimaryPlaceWhileAnAgentRuns() {
    TaskRepo primary = TaskRepo.of("api", "/api-wt");
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of(null, null, TaskStatus.REVIEWED).repos(List.of(primary, web)).build());
    when(screens.windowState("ABC-42")).thenReturn(WindowScreen.WindowState.AGENT_RUNNING);

    departure.yieldPrimary("ABC-42");

    assertThat(state.task("ABC-42").orElseThrow().placement().projects())
        .containsExactly("api", "web");
  }

  @Test
  void keepsThePrimaryRepositoryWhereTheSessionsWindowCannotBeRead() {
    TaskRepo primary = TaskRepo.of("api", "/api-wt");
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of(null, null, TaskStatus.REVIEWED).repos(List.of(primary, web)).build());
    when(screens.windowState("ABC-42")).thenThrow(new WindowsUnreadable("no tmux"));

    boolean left = departure.leaveWorkless("ABC-42", primary, "it holds no work");

    assertThat(left).isFalse();
  }

  @Test
  void keepsTheOnlyRepositoryThoughItHoldsNoWork() {
    TaskRepo only = TaskRepo.of("api", "/api-wt");
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of(null, null, TaskStatus.REVIEWED).repos(List.of(only)).build());

    boolean left = departure.leaveWorkless("ABC-42", only, "it holds no work");

    assertThat(left).isFalse();
    assertThat(state.task("ABC-42").orElseThrow().placement().projects()).containsExactly("api");
  }
}
