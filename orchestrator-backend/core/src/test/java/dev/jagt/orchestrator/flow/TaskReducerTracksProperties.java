package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.util.ArrayList;
import java.util.List;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;

class TaskReducerTracksProperties {

  private static final TaskReducer REDUCER =
      new TaskReducer(new TaskChart(Composition.builtIn()), _ -> {}, _ -> {}, _ -> {}, _ -> {});

  @Property
  void tickLeavesCiPollingWhateverTracksMergedWhileEveryOpenTrackIsSettled(
      @ForAll("trackMixes") List<TaskRepo> tracks, @ForAll boolean approved) {
    TaskState polling =
        TaskStateBuilder.of("api", "/wt", TaskStatus.CI_POLLING)
            .repos(tracks)
            .round(rb -> rb.approved(approved))
            .build()
            .withChecks(c ->
                c.withHead("aaa").withUnresolvedThreads(0).toBuilder()
                    .pipelineStatus("success")
                    .checksTip("aaa")
                    .headTip("aaa")
                    .build());

    TaskState ticked = REDUCER.standing().ticked(polling, 60_000, () -> false, _ -> null, 0);

    assertThat(ticked.standing().status()).isIn(TaskStatus.REVIEWED, TaskStatus.APPROVED);
  }

  @Provide
  Arbitrary<List<TaskRepo>> trackMixes() {
    Arbitrary<TaskRepo> others =
        Arbitraries.of(
            TaskRepo.of("web", "/wt-web").withMrUrl("http://mr/web"),
            TaskRepo.of("web", "/wt-web").withMrUrl("http://mr/web").withMerged(true),
            TaskRepo.of("web", "/wt-web").withMrUrl("http://mr/web").withMergedByHost(),
            TaskRepo.of("web", "/wt-web"));
    return others
        .list()
        .ofMaxSize(2)
        .map(rest -> {
          List<TaskRepo> tracks = new ArrayList<>();
          tracks.add(TaskRepo.of("api", "/wt").withMrUrl("http://mr/api"));
          tracks.addAll(rest);
          return tracks;
        });
  }
}
