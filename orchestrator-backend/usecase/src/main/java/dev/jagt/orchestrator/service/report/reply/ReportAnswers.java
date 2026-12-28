package dev.jagt.orchestrator.service.report.reply;

import dev.jagt.orchestrator.flow.StageStatuses;
import dev.jagt.orchestrator.service.HandBack;
import dev.jagt.orchestrator.task.TaskStatus;
import org.jspecify.annotations.Nullable;

/** What a session is told about the status its report landed on, and who reads it next. */
public final class ReportAnswers {

  private ReportAnswers() {}

  public static String of(
      String taskId,
      TaskStatus asked,
      TaskStatus landed,
      @Nullable String shortMessage,
      HandBack.Reader reader) {
    String said = shortMessage == null ? "" : " (" + shortMessage + ")";
    if (landed != asked && !StageStatuses.awaitingVerification(landed)) {
      return "Task "
          + taskId
          + " stays "
          + landed
          + ": that one is a human's to move on from. Your line"
          + " was recorded"
          + said;
    }
    String early =
        landed == asked || StageStatuses.awaitsReview(asked)
            ? ""
            : ": a push or request goes only after a passed verification run";
    return "Task " + taskId + " -> " + landed + early + said + readNext(landed, reader);
  }

  private static String readNext(TaskStatus landed, HandBack.Reader reader) {
    if (reader == HandBack.Reader.NONE) {
      return "";
    }
    return StageStatuses.awaitingVerification(landed)
        ? "; verification runs first, and "
            + reader.named()
            + " reads this round once it passes; end your turn"
        : "; " + reader.named() + " reads this round next; end your turn";
  }
}
