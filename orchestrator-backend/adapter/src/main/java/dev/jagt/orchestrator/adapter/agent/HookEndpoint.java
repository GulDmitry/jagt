package dev.jagt.orchestrator.adapter.agent;

import dev.jagt.orchestrator.config.declared.EndpointProperties;
import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.protocol.SessionHookReport;
import java.nio.file.Path;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * A hook is run by the harness rather than by the model, so what arrives here costs no tokens and
 * still arrives from a session that has run out of them. Which session it is comes from what jagt
 * wrote into the line, not from what the vendor hands the hook.
 */
@Component
public class HookEndpoint {

  public static final int GATE_SECONDS = 10;

  private final String url;
  private final String gateUrl;
  private final HostMachine host;

  public HookEndpoint(
      EndpointProperties endpoints, @Value("${server.port}") int port, HostMachine host) {
    String base = "http://127.0.0.1:" + port + "/api/agent";
    url = Objects.requireNonNullElse(endpoints.hookUrl(), base + "/session");
    gateUrl = Objects.requireNonNullElse(endpoints.gateUrl(), base);
    this.host = host;
  }

  /**
   * Same shape, another address; the answer is a verdict, and refusing it when jagt is unreachable
   * would make a stopped backend look like a rule.
   */
  public String gateCommand(Path worktree) {
    return command(worktree, "tool", gateUrl);
  }

  /**
   * A prompt hook waits for a fresh session to launch before it answers, so it is allowed longer
   * than the rest.
   */
  public String promptCommand(Path worktree) {
    return command(worktree, "prompt", url, GATE_SECONDS);
  }

  public String readGateUrl(String fence) {
    return gateUrl + "/read/" + fence;
  }

  /** Where a fenced run's tool-result sizes are appended, one line each. */
  public Path resultFile(String fence) {
    return host.temp().resolve("jagt-read-" + fence + ".sizes");
  }

  /**
   * Appends the byte size of the result's hook payload, the result and its envelope; a failure to
   * append changes nothing.
   */
  public String readResultCommand(String fence) {
    return "wc -c >> " + WorktreeWiring.shellQuote(resultFile(fence).toString()) + " || true";
  }

  /** A headless read's gate fails closed: exit 2 refuses the call when jagt cannot answer. */
  public String readGateCommand(String fence) {
    return "curl -sf -m 5 -X POST --data-binary @- -H 'Content-Type: application/json' "
        + WorktreeWiring.shellQuote(readGateUrl(fence))
        + " || { echo 'jagt could not judge this call' >&2; exit 2; }";
  }

  /**
   * Capped and always successful: a hook reporting a failure would put jagt's plumbing in front of
   * the human, and one that hung would hold up the session. A harness adds a hook's stdout to the
   * session's context, so the answer is printed; {@code -f} keeps an error page out of that context
   * by printing nothing on failure. Whatever the harness hands the hook rides along on stdin,
   * unparsed by the shell. The session start rides in a header read from the process's own
   * environment, so a hook of a session that has since restarted still names the start it began on.
   */
  public String command(Path worktree, String state) {
    return command(worktree, state, url);
  }

  private String command(Path worktree, String state, String base) {
    return command(worktree, state, base, 2);
  }

  private String command(Path worktree, String state, String base, int seconds) {
    return "curl -sf -m "
        + seconds
        + " -X POST --data-binary @- -H 'Content-Type: application/json' -H "
        + WorktreeWiring.shellQuote(
            McpEndpoint.CALLER_HEADER + ": " + McpEndpoint.callerHeaderValue(worktree))
        + " -H \""
        + SessionHookReport.START_HEADER
        + ": ${"
        + SessionHookReport.SESSION_START_ENV
        + "}\" "
        + WorktreeWiring.shellQuote(base + "/" + state)
        + " || true";
  }
}
