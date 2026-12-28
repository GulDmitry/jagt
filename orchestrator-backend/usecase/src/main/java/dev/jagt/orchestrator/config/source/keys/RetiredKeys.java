package dev.jagt.orchestrator.config.source.keys;

import dev.jagt.orchestrator.flow.role.Arbiter;
import java.util.Map;

/**
 * The keys of {@code jagt.yml} nothing reads any more, dotted below the root, each with what
 * replaces it.
 */
public final class RetiredKeys {

  private static final Map<String, String> REASONS =
      Map.of(
          "ui", "the board is the only surface",
          "webTerminal", "`focus` raises the terminal window",
          "dashboard", "nothing renders a console table",
          "openWarpWindow", "write `terminal: none` for no terminal window",
          "openTerminalWindow", "write `terminal: none` for no terminal window",
          "agent.model", "a session starts on the first rung of `agent.tiers`",
          "codeReview.mergeRequestDefaults",
              "the code host's own settings squash and remove the branch",
          "codeReview.repliesToPeopleUnasked",
              "`reply` in `roles." + Arbiter.ID + ".mine` keeps the replies to people yours");

  private RetiredKeys() {}

  public static Map<String, String> reasons() {
    return REASONS;
  }
}
