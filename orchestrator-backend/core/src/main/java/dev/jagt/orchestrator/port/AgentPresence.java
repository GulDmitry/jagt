package dev.jagt.orchestrator.port;

import dev.jagt.orchestrator.task.observe.Reading;

/** Whether a task's agent process runs, as a look at its window just found. */
@FunctionalInterface
public interface AgentPresence {

  /** Whether the agent runs; {@code Unreadable} where the look could not tell. */
  Reading<Boolean> agentLive(String taskId);
}
