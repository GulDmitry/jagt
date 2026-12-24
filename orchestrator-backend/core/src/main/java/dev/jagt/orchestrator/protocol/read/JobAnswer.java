package dev.jagt.orchestrator.protocol.read;

import dev.jagt.orchestrator.protocol.Schema;
import dev.jagt.orchestrator.protocol.Schema.Need;

/** The one answer shape of a custom job: what to read, and whether it is worth interrupting for. */
public final class JobAnswer {

  public static final Schema SCHEMA =
      Schema.answer()
          .field("summary", "string", Need.REQUIRED, null)
          .field("notify", "boolean", Need.REQUIRED, null)
          .field("failure", "string", Need.REQUIRED, null);

  private JobAnswer() {}
}
