package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.ChecksUnread;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.StepBeat;
import java.util.Map;
import org.junit.jupiter.api.Test;

class HostReadBeatTest {

  private static final TaskReducer reducer =
      new TaskReducer(new TaskChart(Composition.builtIn()), stale -> {}, gap -> {});

  @Test
  void laterUnreadReadKeepsTheClockOfTheFirstOnTheSameRequest() {
    TaskState unread =
        TaskState.builder("api", "/wt", TaskStatus.CI_POLLING)
            .mrUrl("http://mr/1")
            .beats(Map.of("HOST_READ", new StepBeat(1_000, 1_000, 0, 0, "http://mr/1")))
            .build();

    TaskState again = reducer.checksUnread(unread, new ChecksUnread(9_000, "403"));

    assertThat(again.standing().beats().get("HOST_READ"))
        .extracting(StepBeat::since, StepBeat::lastAt)
        .containsExactly(1_000L, 1_000L);
  }

  @Test
  void unreadReadOnNewRequestCountsTheClockAfresh() {
    TaskState replaced =
        TaskState.builder("api", "/wt", TaskStatus.CI_POLLING)
            .mrUrl("http://mr/2")
            .beats(Map.of("HOST_READ", new StepBeat(1_000, 1_000, 0, 0, "http://mr/1")))
            .build();

    TaskState unread = reducer.checksUnread(replaced, new ChecksUnread(9_000, "403"));

    assertThat(unread.standing().beats().get("HOST_READ"))
        .extracting(StepBeat::since, StepBeat::lastAt)
        .containsExactly(9_000L, 9_000L);
  }

  @Test
  void listedReadEndsTheBeat() {
    TaskState unread =
        TaskState.builder("api", "/wt", TaskStatus.CI_POLLING)
            .mrUrl("http://mr/1")
            .beats(Map.of("HOST_READ", new StepBeat(1_000, 1_000, 0, 0, "http://mr/1")))
            .build();

    TaskState listed = reducer.checksRead(unread, "running", "aaa");

    assertThat(listed.standing().beats()).doesNotContainKey("HOST_READ");
  }

  @Test
  void liftCountsTheClockAfresh() {
    TaskState stopped =
        TaskState.builder("api", "/wt", TaskStatus.CI_POLLING)
            .mrUrl("http://mr/1")
            .beats(Map.of("HOST_READ", new StepBeat(1_000, 1_000, 0, 0, "http://mr/1")))
            .build()
            .withStop(new TaskStop(TaskStop.Trigger.CHECKS, 2_000, "checks cannot be read"));

    TaskState lifted = reducer.lift(stopped, 9_000);

    assertThat(lifted.standing().beats().get("HOST_READ"))
        .extracting(StepBeat::since, StepBeat::lastAt)
        .containsExactly(9_000L, 9_000L);
  }
}
