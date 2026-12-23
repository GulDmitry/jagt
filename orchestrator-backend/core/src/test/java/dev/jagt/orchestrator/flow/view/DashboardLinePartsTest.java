package dev.jagt.orchestrator.flow.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.PartRun;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class DashboardLinePartsTest {

  private final PartRun running = PartRun.declared("p1", "api", "the endpoint", List.of());
  private final PartRun asking =
      PartRun.declared("p2", "web", "the page", List.of()).withAsks("part p2 asked 11 times");

  @Test
  @Tag("scenario:board-workspace/a-task-of-parts")
  void saysNeedsInputNamingThePartAsking() {
    TaskState task =
        TaskStateBuilder.of("p", "/wt", TaskStatus.IN_PROGRESS)
            .build()
            .withGate(g -> g.withParts(List.of(running, asking)));

    DashboardLine.Line line = DashboardLine.forTask(task, null, null, null);

    assertThat(line.text()).isEqualTo("NEEDS INPUT: part p2 asked 11 times");
  }

  @Test
  void listsEachPartWithItsStateInTheViewOfTheOneRow() {
    PartRun ended = PartRun.declared("p0", "docs", "the guide", List.of()).withEnded(true);
    PartRun waiting = PartRun.declared("p3", "web", "the link", List.of("p1"));
    List<PartRun> parts = List.of(ended, running, asking, waiting);

    List<PartRun.State> states = parts.stream().map(part -> part.stateIn(parts)).toList();

    assertThat(states)
        .containsExactly(
            PartRun.State.ENDED,
            PartRun.State.RUNNING,
            PartRun.State.ASKING,
            PartRun.State.WAITING);
  }
}
