package dev.jagt.orchestrator.task.stop;

/**
 * A stop a rule found due: the trigger and what the rule saw; it becomes a {@link TaskStop} once.
 */
public record StopDue(TaskStop.Trigger trigger, String evidence) {}
