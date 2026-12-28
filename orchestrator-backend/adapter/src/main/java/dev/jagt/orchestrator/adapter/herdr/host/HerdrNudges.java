package dev.jagt.orchestrator.adapter.herdr.host;

import dev.jagt.orchestrator.adapter.herdr.HerdrApi;
import dev.jagt.orchestrator.adapter.herdr.HerdrReads;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/** A message to a window's agent, sent through herdr's own prompt call. */
@Service
@ConditionalOnProperty(name = "orchestrator.multiplexer", havingValue = "herdr")
@RequiredArgsConstructor
public class HerdrNudges {

  private static final String WAIT_RAN_OUT = "timeout";
  private static final String AGENT_BLOCKED = "agent_blocked";
  private static final String AGENT_UNKNOWN = "agent_not_found";
  private static final long WAIT_MS = 10_000;

  private final HerdrApi api;
  private final HerdrReads reads;

  /**
   * Whether herdr took the message: it submits the prompt and waits for the turn, so a wait that
   * ran out still sent it; a blocked agent is sent nothing; a pane with no agent herdr knows gets
   * the keystrokes.
   */
  boolean nudge(String session, HerdrReads.Window window, String message) {
    boolean sent = api.ifPaneThere(() -> prompted(session, window, message)).orElse(false);
    if (sent) {
      reads.changed();
    }
    return sent;
  }

  private boolean prompted(String session, HerdrReads.Window window, String message) {
    try {
      api.call(
          session,
          "agent.prompt",
          Map.of(
              "target",
              window.paneId(),
              "text",
              message,
              "wait",
              Map.of("until", List.of("done"), "timeout_ms", WAIT_MS)));
      return true;
    } catch (HerdrApi.Failed failed) {
      if (WAIT_RAN_OUT.equals(failed.code())) {
        return true;
      }
      if (AGENT_BLOCKED.equals(failed.code())) {
        return false;
      }
      if (!AGENT_UNKNOWN.equals(failed.code())) {
        throw failed;
      }
      api.call(
          session,
          "pane.send_input",
          Map.of("pane_id", window.paneId(), "text", message, "keys", List.of("enter")));
      return true;
    }
  }
}
