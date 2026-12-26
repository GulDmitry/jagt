package dev.jagt.orchestrator.service.master;

import dev.jagt.orchestrator.flow.TaskReducer;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.master.Master;
import dev.jagt.orchestrator.task.observe.Writing;
import dev.jagt.orchestrator.task.text.Blank;
import java.nio.file.Path;
import java.util.Optional;
import java.util.function.BiFunction;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/** The seal binding a stored review to the task: what the reviewer wrote, and no one else. */
@Service
@RequiredArgsConstructor
public class ReviewSeal {

  private final StateService state;

  /** How the seal was brought in line with the file: gone where the task left the state. */
  Writing reconcile(String taskId, TaskState task, Path file, byte[] bytes) {
    String fingerprint = JagtJson.fingerprint(bytes);
    Master sealed = task.work().arbiterOrNone();
    if (!fingerprint.equals(sealed.seal())) {
      return clearSeal(taskId, task);
    }
    Optional<StoredReview> parsed = JagtJson.parse(file, bytes, StoredReview.class);
    if (parsed.isEmpty()) {
      return clearSeal(taskId, task);
    }
    long round = parsed.get().round();
    if (round == sealed.sealedRound()) {
      return new Writing.Written();
    }
    return reduced(
        taskId,
        (reducer, current) ->
            sealedAs(current, fingerprint) && current.work().arbiterOrNone().sealedRound() != round
                ? reducer.standIn().arbiterSealed(current, fingerprint, round)
                : current);
  }

  Writing clearSeal(String taskId, TaskState task) {
    String held = task.work().arbiterOrNone().seal();
    if (held.isEmpty()) {
      return new Writing.Written();
    }
    return reduced(
        taskId,
        (reducer, current) ->
            current.work().arbiterOrNone().seal().equals(held)
                ? reducer.standIn().arbiterVerdictGone(current)
                : current);
  }

  private Writing reduced(String taskId, BiFunction<TaskReducer, TaskState, TaskState> update) {
    return state.reduce(taskId, update)
        ? new Writing.Written()
        : new Writing.Gone("task " + taskId);
  }

  private static boolean sealedAs(TaskState task, String fingerprint) {
    return fingerprint.equals(task.work().arbiterOrNone().seal());
  }

  /**
   * The fingerprint is recorded before the file lands, so a reader never meets a verdict without
   * its seal.
   */
  synchronized Writing store(String taskId, TaskState task, StoredReview review) {
    return JagtJson.serialise(review)
        .map(bytes -> {
          String fingerprint = JagtJson.fingerprint(bytes);
          state.reduce(
              taskId,
              (reducer, current) ->
                  reducer.standIn().arbiterSealed(current, fingerprint, review.round()));
          return JagtJson.write(
              JagtJson.in(String.valueOf(task.placement().worktreePath()), MasterReview.STORED),
              bytes);
        })
        .orElseGet(() -> new Writing.Unwritten("the review could not be serialised"));
  }

  static @Nullable Path storedFile(TaskState task) {
    String worktree = Blank.toNull(task.placement().worktreePath());
    return worktree == null ? null : JagtJson.in(worktree, MasterReview.STORED);
  }

  static @Nullable Path file(TaskState task) {
    String worktree = Blank.toNull(task.placement().worktreePath());
    return worktree == null ? null : Path.of(worktree).resolve(MasterReview.FILE);
  }
}
