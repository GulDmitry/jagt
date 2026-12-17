package dev.jagt.orchestrator.protocol.read;

import dev.jagt.orchestrator.protocol.Schema;
import dev.jagt.orchestrator.protocol.Schema.Need;

/**
 * What an answer listing work items has to hold. Keys and nothing else: what an item IS comes from
 * its own read, so the list that names one may not also describe it.
 */
public final class TicketSearch {

  public static final Schema SCHEMA =
      Schema.answer()
          .field("failure", "string", Need.REQUIRED, null)
          .texts("keys", Need.REQUIRED, null);

  private TicketSearch() {}
}
