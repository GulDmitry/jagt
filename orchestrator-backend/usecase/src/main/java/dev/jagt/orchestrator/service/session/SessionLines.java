package dev.jagt.orchestrator.service.session;

/** A line typed into a task's running session; fails where none is running. */
@FunctionalInterface
public interface SessionLines {

  String say(String taskId, String line);
}
