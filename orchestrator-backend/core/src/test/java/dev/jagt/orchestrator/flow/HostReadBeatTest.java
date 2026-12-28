package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.port.codehost.PushedTips;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.ChecksUnread;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.StepBeat;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class HostReadBeatTest {

  private static final TaskReducer REDUCER =
      new TaskReducer(new TaskChart(Composition.builtIn()), _ -> {}, _ -> {}, _ -> {}, _ -> {});

  private final TaskRepo requested = TaskRepo.of("api", "/wt").withMrUrl("http://mr/1");

  @Test
  void laterUnreadReadKeepsTheClockOfTheFirstOnTheSameRequest() {
    TaskState unread =
        TaskStateBuilder.of("api", "/wt", TaskStatus.CI_POLLING)
            .repos(List.of(requested))
            .standing(sb ->
                sb.beats(Map.of("HOST_READ", new StepBeat(1_000, 1_000, 0, 0, "http://mr/1"))))
            .build();

    TaskState again = REDUCER.hosts().checksUnread(unread, new ChecksUnread(9_000, "403"));

    assertThat(again.standing().beats().get("HOST_READ"))
        .extracting(StepBeat::since, StepBeat::lastAt)
        .containsExactly(1_000L, 1_000L);
  }

  @Test
  void unreadReadOnNewRequestCountsTheClockAfresh() {
    TaskState replaced =
        TaskStateBuilder.of("api", "/wt", TaskStatus.CI_POLLING)
            .repos(List.of(TaskRepo.of("api", "/wt").withMrUrl("http://mr/2")))
            .standing(sb ->
                sb.beats(Map.of("HOST_READ", new StepBeat(1_000, 1_000, 0, 0, "http://mr/1"))))
            .build();

    TaskState unread = REDUCER.hosts().checksUnread(replaced, new ChecksUnread(9_000, "403"));

    assertThat(unread.standing().beats().get("HOST_READ"))
        .extracting(StepBeat::since, StepBeat::lastAt)
        .containsExactly(9_000L, 9_000L);
  }

  @Test
  void listedReadEndsTheBeat() {
    TaskState unread =
        TaskStateBuilder.of("api", "/wt", TaskStatus.CI_POLLING)
            .repos(List.of(requested))
            .standing(sb ->
                sb.beats(Map.of("HOST_READ", new StepBeat(1_000, 1_000, 0, 0, "http://mr/1"))))
            .build();

    TaskState listed =
        REDUCER.hosts().checksRead(unread, Pipeline.RUNNING, new PushedTips("aaa"), List.of());

    assertThat(listed.standing().beats()).doesNotContainKey("HOST_READ");
  }

  @Test
  void liftCountsTheClockAfresh() {
    TaskState stopped =
        TaskStateBuilder.of("api", "/wt", TaskStatus.CI_POLLING)
            .repos(List.of(requested))
            .standing(sb ->
                sb.beats(Map.of("HOST_READ", new StepBeat(1_000, 1_000, 0, 0, "http://mr/1"))))
            .build()
            .withWork(w ->
                w.withStop(new TaskStop(TaskStop.Trigger.CHECKS, 2_000, "checks cannot be read")));

    TaskState lifted = REDUCER.standing().lift(stopped, 9_000);

    assertThat(lifted.standing().beats().get("HOST_READ"))
        .extracting(StepBeat::since, StepBeat::lastAt)
        .containsExactly(9_000L, 9_000L);
  }
}
