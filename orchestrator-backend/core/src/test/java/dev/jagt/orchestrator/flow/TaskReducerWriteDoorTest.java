package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class TaskReducerWriteDoorTest {

  @Test
  void tellsTwoStatusesLandedInOneStepAndStillWritesThem() {
    List<InvariantBreak> told = new ArrayList<>();
    TaskChart chart = mock(TaskChart.class);
    when(chart.effects(any(), any()))
        .thenReturn(
            List.of(
                new TaskEffect.Lands(TaskStatus.REVIEWED),
                new TaskEffect.Lands(TaskStatus.APPROVED)));
    TaskReducer reducer = new TaskReducer(chart, _ -> {}, _ -> {}, told::add, _ -> {});
    TaskState task = TaskStateBuilder.of("api", "/wt", TaskStatus.CI_POLLING).build();

    TaskState after = reducer.reduce(task, new TaskMove.Verified(true), null, false, 10L);

    assertThat(after.standing().status()).isEqualTo(TaskStatus.APPROVED);
    assertThat(told)
        .extracting(InvariantBreak::invariant, InvariantBreak::move)
        .containsExactly(tuple("S1", "Verified"));
  }
}
