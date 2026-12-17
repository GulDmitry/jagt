package dev.jagt.orchestrator.service.master;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.StatusChange;
import java.util.List;

public record TestSilentAfterShipTaskBuilder(
    String worktree, long shippedAt, long movedAt, long quietSince, ActionOrigin mover) {

  public static TestSilentAfterShipTaskBuilder silentAfterShipTask(
      String worktree, long shippedAt, long movedAt, long quietSince, ActionOrigin mover) {
    return new TestSilentAfterShipTaskBuilder(worktree, shippedAt, movedAt, quietSince, mover);
  }

  public TaskState build() {
    return TaskStateBuilder.of("proj", worktree, TaskStatus.IN_PROGRESS)
        .standing(sb ->
            sb.history(
                List.of(
                    new StatusChange(TaskStatus.SHIPPING, shippedAt, ActionOrigin.MASTER),
                    new StatusChange(TaskStatus.IN_PROGRESS, movedAt, mover))))
        .work(wb -> wb.session(Session.defaults().withQuietSince(quietSince)))
        .build();
  }
}
