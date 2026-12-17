package dev.jagt.orchestrator.protocol;

import dev.jagt.orchestrator.protocol.Schema.Need;
import java.util.Collection;

/**
 * One line of free text mapped onto one command of the grammar — a proposal, never an execution.
 * The answer is CONSTRAINED to the commands and tasks the board offers: a word off the list cannot
 * be decoded.
 */
public final class CommandRead {

  public static final String NONE = "none";

  private CommandRead() {}

  /** The task choice may also be empty: {@code do} and {@code resume} act on no task. */
  public static Schema schemaFor(Collection<String> commands, Collection<String> tasks) {
    return Schema.answer()
        .choice("command", WireValues.withNone(commands, NONE), Need.REQUIRED, null)
        .choice("task", WireValues.withNone(tasks, ""), Need.REQUIRED, null)
        .field("ticket", "string", Need.REQUIRED, null)
        .field("reason", "string", Need.REQUIRED, null);
  }
}
