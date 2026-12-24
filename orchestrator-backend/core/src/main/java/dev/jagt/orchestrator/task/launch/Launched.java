package dev.jagt.orchestrator.task.launch;

import org.jspecify.annotations.Nullable;

/**
 * What a launch or a resume answers: the task it now has, null when it made none, and the sentence
 * to show a human. Declining is an ordinary answer rather than a failure, so a surface must not
 * read a null task as success.
 */
public record Launched(@Nullable String taskId, String message, Reason reason) {

  public static Launched refused(String message) {
    return refused(Reason.OTHER, message);
  }

  public static Launched refused(Reason reason, String message) {
    return new Launched(null, message, reason);
  }

  public static Launched created(String taskId, String message) {
    return new Launched(taskId, message, Reason.OTHER);
  }

  public boolean created() {
    return taskId != null;
  }

  public enum Reason {
    NOTHING_TO_DO,
    NO_BRANCH_NAME,
    BRANCH_EXISTS,
    WAITING,
    OTHER
  }
}
