package dev.jagt.orchestrator.service.master;

/**
 * How a Master read reaches the ticket: {@code mcp} where a tracker server loads, and the tracker
 * field holding the acceptance criteria, blank where there is none.
 */
public record TicketReach(boolean mcp, String criteriaField) {

  /** Where no MCP server loads, no ticket the round does not quote was read. */
  String reading(String judged) {
    if (!mcp) {
      return "The ticket was not read: rule only on the "
          + judged
          + ", and call any premise resting on the ticket unproven.";
    }
    return "Read the ticket with your MCP tools."
        + (criteriaField.isBlank()
            ? ""
            : " Its acceptance criteria sit in the tracker field \"" + criteriaField + "\".");
  }
}
