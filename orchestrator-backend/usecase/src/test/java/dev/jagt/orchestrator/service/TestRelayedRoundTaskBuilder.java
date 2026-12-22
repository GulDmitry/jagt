package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.review.RoundKey;
import dev.jagt.orchestrator.task.review.RoundTrail;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.StatusChange;
import java.nio.file.Path;
import java.util.List;

public record TestRelayedRoundTaskBuilder(Path worktree) {

  public static TestRelayedRoundTaskBuilder relayedRoundTask(Path worktree) {
    return new TestRelayedRoundTaskBuilder(worktree);
  }

  public TaskState build() {
    return TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.CI_POLLING)
        .round(rb ->
            rb.trail(
                RoundTrail.none()
                    .withRound(
                        new RoundTrail.Round(
                            1_000, 2, "a", RoundKey.stored("thread t1 note_1\njob unit-tests")))))
        .build();
  }

  public TaskState buildShippedAt(long shippedAt) {
    return TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.CI_POLLING)
        .standing(sb ->
            sb.history(
                List.of(new StatusChange(TaskStatus.SHIPPING, shippedAt, ActionOrigin.MASTER))))
        .round(rb ->
            rb.trail(
                RoundTrail.none()
                    .withRound(
                        new RoundTrail.Round(
                            1_000, 2, "a", RoundKey.stored("thread t1 note_1\njob unit-tests")))))
        .build();
  }
}
