package dev.jagt.orchestrator.service.master;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.observe.Writing;
import dev.jagt.orchestrator.task.plan.Artifact;
import dev.jagt.orchestrator.task.text.AtomicFiles;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * What the Master session leaves behind about one task: every role's answer as jagt received it,
 * and the same rendered for a human beside the diff, which nothing reads back. It is the ONE thing
 * the reviewer writes.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MasterReview {

  public static final String FILE = Artifact.REVIEW.fileName();
  static final String STORED = "master-review.json";

  private final ReviewSeal seal;

  /** What the reviewer concluded, or empty where it has not written. */
  public Optional<MasterVerdict> of(TaskState task) {
    return stored(task).map(MasterVerdict::of);
  }

  Optional<StoredReview> stored(TaskState task) {
    Path file = ReviewSeal.storedFile(task);
    if (file == null) {
      return Optional.empty();
    }
    return JagtJson.bytes(file).flatMap(bytes -> verified(task, file, bytes));
  }

  private Optional<StoredReview> verified(TaskState task, Path file, byte[] bytes) {
    if (JagtJson.fingerprint(bytes).equals(task.work().arbiterOrNone().seal())) {
      return JagtJson.parse(file, bytes, StoredReview.class);
    }
    log.atWarn()
        .setMessage("master review not written by jagt")
        .addKeyValue("alias", task.ticket().alias())
        .addKeyValue("file", file)
        .addKeyValue("cause", "fingerprint differs from the stored one")
        .log();
    return Optional.empty();
  }

  /**
   * What the first file that could not be written says; the typed record is written last, so it
   * never runs ahead.
   */
  public Writing write(String taskId, TaskState task, StoredReview review, String markdown) {
    Path file = ReviewSeal.file(task);
    if (file == null) {
      return new Writing.Unwritten("the task holds no worktree");
    }
    Optional<Writing.Gone> dropped = JagtJson.gone(file);
    if (dropped.isPresent()) {
      return dropped.get();
    }
    try {
      AtomicFiles.write(file, markdown);
    } catch (IOException unwritable) {
      log.atError()
          .setMessage("master review unwritable")
          .addKeyValue("file", file)
          .addKeyValue("cause", unwritable.toString())
          .log();
      return new Writing.Unwritten(unwritable.toString());
    }
    return seal.store(taskId, task, review);
  }

  /**
   * Makes the stored verdict answer the hand-back in front; empty where there was none, else how it
   * was stored again.
   */
  public Optional<Writing> restamp(String taskId, TaskState task) {
    return stored(task)
        .map(review -> seal.store(taskId, task, review.withRound(task.work().turnOrNone().id())));
  }

  /**
   * Tells the master region what the verdict file says now: the round it answers, or that it is
   * gone or not jagt's, or not a verdict this build can read. A file that could not be read says
   * nothing, so the seal stands. The answer is how the region was told.
   */
  public Writing settle(String taskId, TaskState task) {
    Path file = ReviewSeal.storedFile(task);
    if (file == null || !Files.isRegularFile(file)) {
      return seal.clearSeal(taskId, task);
    }
    return JagtJson.bytes(file)
        .map(bytes -> seal.reconcile(taskId, task, file, bytes))
        .orElseGet(Writing.Written::new);
  }
}
