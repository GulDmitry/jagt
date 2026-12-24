package dev.jagt.orchestrator.protocol.read;

import dev.jagt.orchestrator.protocol.Schema;
import dev.jagt.orchestrator.protocol.Schema.Need;

/** What an answer to a tracker write has to hold: whether it was done, else why not. */
public final class TrackerWritten {

  public static final Schema SCHEMA =
      Schema.answer()
          .field("ok", "boolean", Need.REQUIRED, null)
          .field("failure", "string", Need.REQUIRED, null);

  private TrackerWritten() {}
}
