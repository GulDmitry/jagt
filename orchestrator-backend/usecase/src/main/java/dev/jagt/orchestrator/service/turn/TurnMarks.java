package dev.jagt.orchestrator.service.turn;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * The marks a turn carries on its task: the Master's, the ship's tree and the refused reply's
 * close.
 */
@Component
@RequiredArgsConstructor
public class TurnMarks {

  /** The tree, as {@code WorktreeChanges#state} reads it, on which the Master pressed ship. */
  public static final String PRESSED_SHIP = "press:ship";

  private final StateService stateService;

  /**
   * A reply refused stops its task first, and a stopped task's turn is the human's whatever the
   * Master's profile.
   */
  public void refused(String taskId) {
    stateService.reduce(
        stateService.canonicalTaskId(taskId),
        (reducer, task) -> reducer.turns().turnClosed(task, task.standing().lastActiveAt()));
  }

  public void left(String taskId, String step) {
    stateService.reduce(
        stateService.canonicalTaskId(taskId),
        (reducer, task) -> reducer.standIn().arbiterLeft(task, step));
  }

  public void took(String taskId) {
    stateService.reduce(
        stateService.canonicalTaskId(taskId),
        (reducer, task) -> reducer.standIn().arbiterTook(task));
  }

  public void askedStop(String taskId, String key) {
    stateService.reduce(
        stateService.canonicalTaskId(taskId),
        (reducer, task) -> reducer.standIn().arbiterAskedStop(task, key));
  }

  public void pressedDeploy(String taskId, String arrival) {
    stateService.reduce(
        stateService.canonicalTaskId(taskId),
        (reducer, task) -> reducer.standIn().arbiterPressedDeploy(task, arrival));
  }

  public void mark(String taskId, String step, String value) {
    stateService.updateTask(
        stateService.canonicalTaskId(taskId), task -> task.withWork(w -> w.withMark(step, value)));
  }

  /** The tree a ship was pressed on, kept on the ship's own step as a digest. */
  public void shippedOn(String taskId, String tree) {
    String digest = HexFormat.of().formatHex(sha256(tree));
    stateService.updateTask(
        stateService.canonicalTaskId(taskId),
        task -> task.withStanding(s -> s.withLastShipTree(digest)));
  }

  private static byte[] sha256(String text) {
    try {
      return MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 is part of every JVM, text: " + text.length(), e);
    }
  }

  public void unmark(String taskId, String step) {
    stateService.updateTask(
        stateService.canonicalTaskId(taskId), task -> task.withWork(w -> w.withoutMark(step)));
  }

  /** The question standing on the task, as the Master's {@code unanswered} mark records it. */
  public static String asked(TaskState task) {
    return task.standing().askedDigest();
  }
}
