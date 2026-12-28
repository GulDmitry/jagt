package dev.jagt.orchestrator.port;

/** Whether the review before a task's ship has settled the change as it stands. */
@FunctionalInterface
public interface ShipReadiness {

  /**
   * True where the change keyed {@code diffKey} was read or its read failed, and no draft is owed.
   */
  boolean mayShip(String taskId, String diffKey);
}
