package dev.jagt.orchestrator.protocol.read;

import dev.jagt.orchestrator.protocol.Schema;
import dev.jagt.orchestrator.protocol.Schema.Need;

/**
 * What a work item says, as one text: read once for every reviewer of a round rather than by each
 * of them.
 */
public final class TicketText {

  public static final Schema SCHEMA =
      Schema.answer()
          .field("text", "string", Need.REQUIRED, null)
          .field("fingerprint", "string", Need.OPTIONAL, null)
          .texts("attachmentTypes", Need.OPTIONAL, null)
          .field("failure", "string", Need.REQUIRED, null);

  private TicketText() {}
}
