package dev.jagt.orchestrator.protocol;

import dev.jagt.orchestrator.protocol.Schema.Need;
import java.util.Collection;

/**
 * Which written rule a human's own placement has just contradicted. Constrained to the rules the
 * install holds plus {@code none}: a model inventing a rule to retire would retire nothing,
 * silently.
 */
public final class RuleRead {

  /** The answer for "none of them", which is the usual one and must stay cheaper than guessing. */
  public static final String NONE = "none";

  private RuleRead() {}

  public static Schema schemaFor(Collection<String> rules) {
    return Schema.answer()
        .field("failure", "string", Need.REQUIRED, null)
        .choice("rule", WireValues.withNone(rules, NONE), Need.REQUIRED, null)
        .field("reason", "string", Need.REQUIRED, null);
  }

  public static Schema pairSchemaFor(Collection<String> rules) {
    return Schema.answer()
        .field("failure", "string", Need.REQUIRED, null)
        .choice("kept", WireValues.withNone(rules, NONE), Need.REQUIRED, null)
        .choice("duplicate", WireValues.withNone(rules, NONE), Need.REQUIRED, null);
  }
}
