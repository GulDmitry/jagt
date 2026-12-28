package dev.jagt.orchestrator.job.conflict;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.DeployReports;
import dev.jagt.orchestrator.flow.deploy.ConflictEnding;
import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.job.deploy.DeployPipelines;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Conflict;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;

class DeployConflictJobTest {

  @TempDir private Path root;
  private final TaskState conflicted =
      TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOY_CONFLICT)
          .build()
          .withWork(w ->
              w.withDeployment(
                  new Deployment(1, List.of(Deployment.Target.of("proj", "dev")), 0, null)
                      .withTarget(
                          "proj",
                          target -> target.withConflict(Conflict.of(Deployment.Cause.MERGE, 1)))));
  private final ConflictRead request = Mockito.mock(ConflictRead.class);
  private final ConflictRead staged = Mockito.mock(ConflictRead.class);
  private StateService state;

  @BeforeEach
  void stateAndTwoReadsEndingTheirOwnConflicts() {
    state = stateService().withRoot(root).build();
    Mockito.when(request.ending()).thenReturn(ConflictEnding.REQUEST_CLOSED);
    Mockito.when(staged.ending()).thenReturn(ConflictEnding.STAGED_FIX);
    Mockito.when(request.read(Mockito.any(), Mockito.any()))
        .thenReturn(ConflictRead.Result.unchanged());
    Mockito.when(staged.read(Mockito.any(), Mockito.any()))
        .thenReturn(ConflictRead.Result.unchanged());
  }

  @Test
  void faultsWithTheCauseOfReadThatCouldNotBeMade() {
    Mockito.when(request.read("ABC-42", conflicted)).thenReturn(ConflictRead.Result.failed("down"));

    JobOutcome outcome =
        new DeployConflictJob(List.of(request, staged), state, new FakeClock())
            .run("ABC-42", conflicted);

    assertThat(outcome).isEqualTo(JobOutcome.faulted("down"));
  }

  @Test
  void redPipelineConflictEndsAndNoLaterReadRunsWhenLaterPipelineOnTheDeployBranchIsGreen() {
    ConfigService config = Mockito.mock(ConfigService.class);
    DeployPipelines pipelines = Mockito.mock(DeployPipelines.class);
    Deployment conflicted =
        new Deployment(
                1,
                List.of(Deployment.Target.of("proj", "dev").withMerge("0123456789abcdef")),
                0,
                null)
            .withTarget(
                "proj",
                target -> target.withConflict(Conflict.of(Deployment.Cause.RED_PIPELINE, 1)));
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOY_CONFLICT)
            .build()
            .withWork(w -> w.withDeployment(conflicted)));
    Mockito.when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of("proj", new ProjectConfig("/repo", "origin/main", "dev", List.of()))));
    Mockito.when(pipelines.redConflictDisproved(Mockito.any())).thenReturn(true);

    new DeployConflictJob(
            List.of(
                new LaterGreenRead(config, pipelines, new DeployReports(state, new FakeClock()))),
            state,
            new FakeClock())
        .runOn(state.tasks());

    TaskState read = state.task("ABC-42").orElseThrow();
    assertThat(Objects.requireNonNull(read.work().deployment()).conflictedTarget()).isEmpty();
  }

  @Test
  void readsTheHostOnceMinuteAndTheWorktreeEveryPass() {
    DeployConflictJob job =
        new DeployConflictJob(
            List.of(request, staged),
            state,
            Clock.fixed(Instant.parse("2026-11-09T10:00:00Z"), ZoneOffset.UTC));

    job.runOn(Map.of("ABC-42", conflicted));
    job.runOn(Map.of("ABC-42", conflicted));

    Mockito.verify(request, Mockito.times(1)).read("ABC-42", conflicted);
    Mockito.verify(staged, Mockito.times(2)).read("ABC-42", conflicted);
  }

  @Test
  void taskConflictingAgainRightAfterItsConflictEndedReadsTheHostInTheFirstPass() {
    DeployConflictJob job =
        new DeployConflictJob(
            List.of(request, staged),
            state,
            Clock.fixed(Instant.parse("2026-11-09T10:00:00Z"), ZoneOffset.UTC));

    job.runOn(Map.of("ABC-42", conflicted));
    job.runOn(Map.of("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED).build()));
    job.runOn(Map.of("ABC-42", conflicted));

    Mockito.verify(request, Mockito.times(2)).read("ABC-42", conflicted);
  }

  @Test
  void readThatEndedTheConflictLeavesTheReadsAfterItUnread() {
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEWED).build());
    Mockito.when(request.read("ABC-42", conflicted)).thenReturn(ConflictRead.Result.of(true));

    new DeployConflictJob(List.of(request, staged), state, new FakeClock())
        .run("ABC-42", conflicted);

    Mockito.verify(staged, Mockito.never()).read(Mockito.eq("ABC-42"), Mockito.any());
  }

  @Test
  void readThatLeftTheConflictStandingHandsTheNextReadTheTaskAsItNowIs() {
    TaskState told =
        conflicted.withStanding(s -> s.withLastChangeWhy("its request was called gone"));
    state.putTask("ABC-42", told);
    Mockito.when(request.read("ABC-42", conflicted)).thenReturn(ConflictRead.Result.of(true));

    new DeployConflictJob(List.of(request, staged), state, new FakeClock())
        .run("ABC-42", conflicted);

    Mockito.verify(staged).read("ABC-42", state.task("ABC-42").orElseThrow());
  }
}
