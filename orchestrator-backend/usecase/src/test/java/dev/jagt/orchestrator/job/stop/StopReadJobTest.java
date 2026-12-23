package dev.jagt.orchestrator.job.stop;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.TaskReducer;
import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.testing.FakeHost;
import dev.jagt.orchestrator.testing.FakeJobFaults;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

class StopReadJobTest {

  private static final TaskReducer REDUCER =
      new TaskReducer(new TaskChart(Composition.builtIn()), _ -> {}, _ -> {}, _ -> {}, _ -> {});

  @TempDir private Path root;
  private final StopReads reads = mock(StopReads.class);
  private StateService state;

  @BeforeEach
  void stateOnDisk() {
    state =
        new StateService(
            new JsonMapper(),
            new OrchestratorPaths(
                    OrchestratorProperties.defaults()
                        .withRoot(root.toString())
                        .withStateFile(root.resolve("state.json").toString()),
                    FakeHost.machine())
                .layout(),
            REDUCER,
            _ -> {});
  }

  @Test
  void readsTheChecksOfTaskStoppedByAnOutsideConditionWhateverAutoReviewSays() {
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
            .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("http://mr/1")))
            .round(rb -> rb.autoReview(false))
            .work(wb -> wb.stop(new TaskStop(TaskStop.Trigger.INFRA, 5, "host down")))
            .build());

    new StopReadJob(reads, new FakeJobFaults()).runOn(state.tasks());

    verify(reads).probe("ABC-42");
  }

  @Test
  void readsTheChecksOfResolvedDeployConflictHeldByAnInfrastructureStop() {
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOY_CONFLICT)
            .work(wb -> wb.stop(new TaskStop(TaskStop.Trigger.INFRA, 5, "host down")))
            .build());

    new StopReadJob(reads, new FakeJobFaults()).runOn(state.tasks());

    verify(reads).probe("ABC-42");
  }

  @Test
  void readsNothingForStopOnlyHumanLifts() {
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
            .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("http://mr/1")))
            .work(wb -> wb.stop(new TaskStop(TaskStop.Trigger.PACE, 5, "too many moves")))
            .build());

    new StopReadJob(reads, new FakeJobFaults()).runOn(state.tasks());

    verify(reads, never()).probe("ABC-42");
  }

  @Test
  void readThatThrewIsReportedAsItsJobsFailure() {
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
            .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("http://mr/1")))
            .work(wb -> wb.stop(new TaskStop(TaskStop.Trigger.INFRA, 5, "host down")))
            .build());
    doThrow(new PortFailure("host unreachable")).when(reads).probe("ABC-42");
    FakeJobFaults faults = new FakeJobFaults();

    new StopReadJob(reads, faults).runOn(state.tasks());

    assertThat(faults.causes()).containsExactly("host unreachable");
  }
}
