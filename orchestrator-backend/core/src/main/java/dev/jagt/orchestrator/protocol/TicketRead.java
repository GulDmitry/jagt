package dev.jagt.orchestrator.protocol;

import static dev.jagt.orchestrator.protocol.WireValues.blank;
import static dev.jagt.orchestrator.protocol.WireValues.webLink;

import dev.jagt.orchestrator.protocol.Schema.Need;
import dev.jagt.orchestrator.task.ticket.TicketFacts;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * What an answer about a work item has to hold. The reader is a model, so an answer in the shape of
 * a schema and empty of facts is the usual failure: these are the rules that tell the two apart and
 * say what to fix.
 */
public final class TicketRead {

  public static final Schema SCHEMA =
      Schema.answer()
          .field("exists", "boolean", Need.REQUIRED, null)
          .field("failure", "string", Need.REQUIRED, null)
          .field("key", "string", Need.REQUIRED, null)
          .field("title", "string", Need.REQUIRED, null)
          .field("trackerProject", "string", Need.REQUIRED, null)
          .texts("labels", Need.REQUIRED, null)
          .field("url", "string", Need.REQUIRED, null)
          .field("trackerStatus", "string", Need.REQUIRED, null)
          .field("assignee", "string", Need.REQUIRED, null)
          .field("type", "string", Need.OPTIONAL, null);

  private TicketRead() {}

  /**
   * Empty means the answer can be acted on. {@code ref} is what was asked for, so a swapped key is
   * caught.
   */
  public static List<Violation> violations(@Nullable String ref, TicketFacts facts) {
    List<Violation> found = new ArrayList<>();
    if (!facts.exists()) {
      return List.of();
    }
    if (blank(facts.key())) {
      found.add(
          new Violation("key", "the item's own key, read back from it, never parsed out of a URL"));
    }
    if (blank(facts.title())) {
      found.add(
          new Violation(
              "title", "the item's summary, or at most eight words written from its description"));
    }
    if (blank(facts.url())) {
      found.add(new Violation("url", "the item's canonical web link; never invent one"));
    } else if (!webLink(facts.url()) && !facts.url().startsWith("file://")) {
      found.add(new Violation("url", "an http(s) or file link, not " + facts.url()));
    }
    // An unassigned item is an answer; a blank status is not, an intake trigger having nothing to
    // fire on.
    if (blank(facts.trackerStatus())) {
      found.add(
          new Violation(
              "trackerStatus",
              "the item's own workflow status, spelled as the tracker" + " spells it"));
    }
    if (answersForAnotherItem(ref, facts.key())) {
      found.add(
          new Violation("key", "the item asked for, which was " + ref + ", not " + facts.key()));
    }
    return List.copyOf(found);
  }

  /** Only a bare key can be compared: a URL names its item in a shape no two trackers share. */
  private static boolean answersForAnotherItem(@Nullable String ref, String key) {
    return ref != null && !ref.contains("://") && !blank(key) && !ref.equalsIgnoreCase(key.strip());
  }
}
