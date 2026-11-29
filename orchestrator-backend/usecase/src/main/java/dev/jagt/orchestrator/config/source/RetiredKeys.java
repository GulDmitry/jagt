package dev.jagt.orchestrator.config.source;

import java.util.Map;

/** The keys of {@code jagt.yml} nothing reads any more, each with what replaces it. */
public final class RetiredKeys {

  private static final Map<String, String> REASONS =
      Map.of(
          "ui", "the board is the only surface",
          "webTerminal", "`focus` raises the terminal window",
          "dashboard", "nothing renders a console table",
          "openWarpWindow", "write `terminal: none` for no terminal window",
          "openTerminalWindow", "write `terminal: none` for no terminal window");

  private RetiredKeys() {}

  public static Map<String, String> reasons() {
    return REASONS;
  }
}
