package dev.jagt.orchestrator.job;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.StatusChange;
import java.util.List;
import lombok.With;

@With
public record TestTicketCloseTaskBuilder(TaskStatus status, List<StatusChange> history) {

  public static TestTicketCloseTaskBuilder ticketCloseTask() {
    return new TestTicketCloseTaskBuilder(TaskStatus.DEPLOYED, List.of());
  }

  public TaskState build() {
    return TaskStateBuilder.of("proj", "/wt", status)
        .standing(sb -> sb.history(history))
        .ticket(tb -> tb.alias("a1"))
        .build();
  }
}
