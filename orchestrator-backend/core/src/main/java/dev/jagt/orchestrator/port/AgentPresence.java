package dev.jagt.orchestrator.port;

/** Whether a task's agent process runs, as a look at its window just found. */
@FunctionalInterface
public interface AgentPresence {

  /** Whether the agent runs; {@code Unread} is thrown where the look could not tell. */
  boolean agentLive(String taskId);

  /** The window could not be read, so neither answer holds. */
  class Unread extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public Unread(String reason) {
      super(reason);
    }

    public Unread(String reason, Throwable cause) {
      super(reason, cause);
    }
  }
}
