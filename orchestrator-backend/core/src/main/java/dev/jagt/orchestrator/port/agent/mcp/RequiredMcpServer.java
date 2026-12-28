package dev.jagt.orchestrator.port.agent.mcp;

/**
 * One server a configured seam reads through; {@code project} is blank for a seam of the install.
 */
public record RequiredMcpServer(String seam, String project, String server) {

  public static final String TRACKER = "tracker";
  public static final String CODE_HOST = "codeHost";

  /** Whether cycle steps wait on this server: the code host's do, the tracker's only show. */
  public boolean holdsWork() {
    return CODE_HOST.equals(seam);
  }
}
