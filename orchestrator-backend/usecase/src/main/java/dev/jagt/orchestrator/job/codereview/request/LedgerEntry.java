package dev.jagt.orchestrator.job.codereview.request;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import dev.jagt.orchestrator.port.codehost.review.AuthorKind;
import dev.jagt.orchestrator.service.Causes;

/**
 * One fact the code reviewer learned of a request, appended once and never changed: what the
 * request is, which change was read, which thread owes an answer, which note was posted, which read
 * failed, which counts the host showed, what a read cost and how the request ended.
 */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "entry")
@JsonSubTypes({
  @JsonSubTypes.Type(value = LedgerEntry.Opened.class, name = "opened"),
  @JsonSubTypes.Type(value = LedgerEntry.Read.class, name = "read"),
  @JsonSubTypes.Type(value = LedgerEntry.Drafted.class, name = "drafted"),
  @JsonSubTypes.Type(value = LedgerEntry.Posted.class, name = "posted"),
  @JsonSubTypes.Type(value = LedgerEntry.Failed.class, name = "failed"),
  @JsonSubTypes.Type(value = LedgerEntry.Signalled.class, name = "signalled"),
  @JsonSubTypes.Type(value = LedgerEntry.Spent.class, name = "spent"),
  @JsonSubTypes.Type(value = LedgerEntry.Ended.class, name = "ended")
})
public sealed interface LedgerEntry {

  /** The request and the task that holds it, blank for a request no task holds. */
  record Opened(String url, String project, String taskId) implements LedgerEntry {}

  /** The change keyed {@code diffKey} was read, or skipped for its size. */
  record Read(String diffKey, Coverage coverage) implements LedgerEntry {

    /** How much of the change the read covered. */
    public enum Coverage {
      REVIEWED,
      SKIPPED
    }
  }

  /** A thread whose newest note awaits an answer from the reviewer. */
  record Drafted(String threadId, AuthorKind authorKind) implements LedgerEntry {}

  /** A note on {@code threadId}, held under {@code noteKey}. */
  record Posted(String threadId, String noteKey) implements LedgerEntry {}

  /** The read of the change keyed {@code diffKey} failed. */
  record Failed(String diffKey, String cause) implements LedgerEntry {

    public Failed {
      cause = Causes.named(cause);
    }
  }

  /** The reactions the host showed under a note: likes, dislikes, resolution. */
  record Signalled(String noteKey, String counts) implements LedgerEntry {}

  /** What a model read of the request cost. */
  record Spent(double costUsd) implements LedgerEntry {}

  /** The request is over, and which way. */
  record Ended(String cause) implements LedgerEntry {}
}
