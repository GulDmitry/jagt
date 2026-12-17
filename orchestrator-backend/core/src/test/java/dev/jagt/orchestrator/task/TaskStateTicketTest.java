package dev.jagt.orchestrator.task;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TaskStateTicketTest {

  @Test
  void takesTheProjectDefaultBaseBranchOnlyWhereTheTaskNamedNone() {
    TaskState own =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.NEW)
            .ticket(tb -> tb.baseBranch("release"))
            .build();
    TaskState blank =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.NEW).ticket(tb -> tb.baseBranch(" ")).build();
    TaskState none = TaskStateBuilder.of("proj", "/wt", TaskStatus.NEW).build();

    assertThat(own.ticket().baseBranchOr("main")).isEqualTo("release");
    assertThat(blank.ticket().baseBranchOr("main")).isEqualTo("main");
    assertThat(none.ticket().baseBranchOr("main")).isEqualTo("main");
  }
}
