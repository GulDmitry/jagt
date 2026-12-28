package dev.jagt.orchestrator.port;

import dev.jagt.orchestrator.task.text.Outside;
import dev.jagt.orchestrator.task.ticket.TicketFacts;
import dev.jagt.orchestrator.task.ticket.TrackerWrite;
import org.jspecify.annotations.Nullable;

/**
 * Which stages of a tracker's workflow jagt acts on: what it may start unasked, and what closes the
 * task working on it. Not a client — the reading stays the assistant's and jagt holds no credential
 * — but the vocabulary those reads are judged against, and that vocabulary is a tracker's own
 * rather than jagt's.
 */
public interface TrackerWorkflow {

  /** The {@code orchestrator.tracker.workflow} value selecting this one. */
  String id();

  /**
   * Whether a name is the key this tracker gives an item, as opposed to a url or a branch named
   * after anything else.
   */
  boolean isItemKey(@Nullable String name);

  /** What the assistant is asked to find, phrased the way THIS tracker is searched. */
  String candidateQuery();

  /**
   * Whether an item's own facts make it one a machine may start. Decided on the facts read back off
   * the item rather than on whatever listed it; a status nobody could read is the caller's to tell
   * apart from one that simply does not match.
   */
  boolean startsWork(TicketFacts facts);

  /** Whether the item has reached the stage that closes the task working on it. */
  boolean closesWork(TicketFacts facts);

  /**
   * How a session learns the item's full text: a tracker with an MCP server is read there, a
   * tracker jagt reads itself hands the text over.
   */
  default String detailsHint(TicketFacts facts) {
    return "Read it via your issue-tracker MCP for full details, then work.";
  }

  /**
   * What the assistant is asked to do, phrased the way THIS tracker is written. The comment is the
   * install's own text and goes in verbatim; a blank part is not asked for.
   */
  default String writeRequest(String ticketKey, TrackerWrite write) {
    return "Change the work item "
        + ticketKey
        + " with the matching tracker MCP tool."
        + (write.transition().isEmpty()
            ? ""
            : " Move it to the status \"" + write.transition() + "\".")
        + (write.comment().isEmpty()
            ? ""
            : " Add this comment, verbatim, as the item's newest comment: "
                + Outside.fence("comment", write.comment()));
  }
}
