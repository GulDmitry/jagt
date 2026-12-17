package dev.jagt.orchestrator.service.turn.end;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.session.Session;

public record TestReportedTurnTaskBuilder(String worktree, TaskStatus status) {

  public static TestReportedTurnTaskBuilder reportedTurnTask(String worktree, TaskStatus status) {
    return new TestReportedTurnTaskBuilder(worktree, status);
  }

  public TaskState build() {
    return TaskStateBuilder.of("proj", worktree, status)
        .ticket(tb -> tb.alias("a1"))
        .work(wb -> wb.session(Session.defaults().withWorkStartedAt(2_000L).withReportedAt(3_000L)))
        .build();
  }
}
