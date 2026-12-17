package dev.jagt.orchestrator.service.master;

import dev.jagt.orchestrator.task.TaskState;
import java.util.List;
import lombok.With;
import org.jspecify.annotations.Nullable;

/**
 * {@code round} names the turn jagt asked about, {@code ownDiff} the task's own diff it read, blank
 * where a role could not read the round; {@code report} is the hand-back's kind and {@code inputs}
 * a digest of the stored texts the round quoted, both null in a review stored before they were
 * kept.
 */
public record StoredReview(
    @With long round,
    String ownDiff,
    @Nullable String report,
    @Nullable String inputs,
    List<RoleRead> reads) {

  static StoredReview of(TaskState task, String ownDiff, String inputs, List<RoleRead> reads) {
    return new StoredReview(
        task.work().turnOrNone().id(), ownDiff, task.standing().report().name(), inputs, reads);
  }

  /**
   * Whether it read what the hand-back in front presents: the same own diff, report kind and quoted
   * texts.
   */
  boolean readsInputsOf(TaskState task, String own, String quoted) {
    return !ownDiff.isBlank() && !quoted.isBlank() && sameRound(task, own, quoted);
  }

  /**
   * {@code quoted} is the texts' digest, then {@code :} and the ticket's, blank while it is unread;
   * an unread ticket is no change, a ticket read where none was is.
   */
  boolean sameRound(TaskState task, String own, String quoted) {
    String[] now = quoted.split(":", 2);
    String[] read = String.valueOf(inputs).split(":", 2);
    String ticketNow = now.length > 1 ? now[1] : "";
    String ticketRead = read.length > 1 ? read[1] : "";
    boolean ticketUnchanged = ticketNow.isEmpty() || ticketNow.equals(ticketRead);
    return ownDiff.equals(own)
        && task.standing().report().name().equals(report)
        && now[0].equals(read[0])
        && ticketUnchanged;
  }
}
