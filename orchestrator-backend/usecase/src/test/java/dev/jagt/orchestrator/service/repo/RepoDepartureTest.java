package dev.jagt.orchestrator.service.repo;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.deploy.DeployStep;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.SessionScreens;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.relay.SessionRelay;
import dev.jagt.orchestrator.service.worktree.RetiredWorktrees;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RepoDepartureTest {

  private final ConfigService config = mock(ConfigService.class);
  private final RetiredWorktrees worktrees = mock(RetiredWorktrees.class);
  private final SessionScreens screens = mock(SessionScreens.class);
  private final SessionRelay relay = mock(SessionRelay.class);
  private final TaskRepo web =
      new TaskRepo("web", "/web-wt", "git@host:g/web.git", "http://mr/web");

  @TempDir private Path root;

  private StateService state;
  private RepoDeparture departure;

  @BeforeEach
  void startsWithAnEmptyState() {
    state = stateService().withRoot(root).build();
    departure =
        new RepoDeparture(
            config, worktrees, new DepartureSession(screens, relay), state, new FakeClock());
  }

  @Test
  void takesSecondaryRepositoryOutOfTheTask() {
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of(null, null, TaskStatus.REVIEWED)
            .repos(List.of(TaskRepo.of("api", "/api-wt"), web))
            .build());
    when(config.load()).thenReturn(ConfigFile.defaults());

    boolean left = departure.leave("ABC-42", web, "its request was closed on the host");

    assertThat(left).isTrue();
    assertThat(state.task("ABC-42").orElseThrow().placement().projects()).containsExactly("api");
    assertThat(state.task("ABC-42").orElseThrow().standing().status())
        .isEqualTo(TaskStatus.REVIEWED);
  }

  @Test
  void keepsThePrimaryRepositoryOfTaskHoldingOthers() {
    TaskRepo primary = TaskRepo.of("api", "/api-wt");
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of(null, null, TaskStatus.REVIEWED).repos(List.of(primary, web)).build());

    boolean left = departure.leave("ABC-42", primary, "its request was closed on the host");

    assertThat(left).isFalse();
    assertThat(state.task("ABC-42").orElseThrow().placement().projects())
        .containsExactly("api", "web");
    verifyNoInteractions(worktrees, relay, screens);
  }

  @Test
  void keepsRepositoryAlreadyDeployedUntilItIsReverted() {
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of(null, null, TaskStatus.DEPLOYED)
            .repos(List.of(TaskRepo.of("api", "/api-wt"), web))
            .work(wb ->
                wb.deployment(
                    Deployment.defaults()
                        .withTargets(
                            List.of(Deployment.Target.of("web", "dev").withMerge("abc123")))))
            .build());

    boolean left = departure.leave("ABC-42", web, "its request was closed on the host");

    assertThat(left).isFalse();
    assertThat(state.task("ABC-42").orElseThrow().placement().projects())
        .containsExactly("api", "web");
    verifyNoInteractions(worktrees, relay, screens);
  }

  @Test
  void takesRepositoryOutWhereTheDeployNeverLandedIt() {
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of(null, null, TaskStatus.DEPLOY_CONFLICT)
            .repos(List.of(TaskRepo.of("api", "/api-wt"), web))
            .work(wb ->
                wb.deployment(
                    Deployment.defaults().withTargets(List.of(Deployment.Target.of("web", "dev")))))
            .build());
    when(config.load()).thenReturn(ConfigFile.defaults());

    boolean left = departure.leave("ABC-42", web, "its request was closed on the host");

    assertThat(left).isTrue();
  }

  @Test
  void stampsTheTimeOfTheDepartureWhereTheConflictedRepositoryLeavesAndTheTaskLandsReviewed() {
    TaskState opened =
        state
            .reducer()
            .deploys()
            .deployStepped(
                TaskStateBuilder.of(null, null, TaskStatus.DEPLOY_CONFLICT)
                    .repos(List.of(TaskRepo.of("api", "/api-wt"), web))
                    .build(),
                new DeployStep.Opened(List.of(Deployment.Target.of("web", "dev"))),
                1_000);
    state.putTask(
        "ABC-42",
        state
            .reducer()
            .deploys()
            .deployStepped(
                opened, new DeployStep.Conflicted("web", Deployment.Cause.MERGE), 1_100));
    when(config.load()).thenReturn(ConfigFile.defaults());

    departure.leave("ABC-42", web, "its request was closed on the host");

    assertThat(state.task("ABC-42").orElseThrow().standing().status())
        .isEqualTo(TaskStatus.REVIEWED);
    assertThat(state.task("ABC-42").orElseThrow().standing().lastActiveAt())
        .isEqualTo(1_792_749_600_000L);
    assertThat(state.task("ABC-42").orElseThrow().standing().history().getLast().at())
        .isEqualTo(1_792_749_600_000L);
  }

  @Test
  void keepsTheOnlyRepositoryOfTask() {
    TaskRepo only = TaskRepo.of("api", "/api-wt");
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of(null, null, TaskStatus.REVIEWED).repos(List.of(only)).build());

    boolean left = departure.leave("ABC-42", only, "you removed it");

    assertThat(left).isFalse();
    assertThat(state.task("ABC-42").orElseThrow().placement().projects()).containsExactly("api");
  }
}
