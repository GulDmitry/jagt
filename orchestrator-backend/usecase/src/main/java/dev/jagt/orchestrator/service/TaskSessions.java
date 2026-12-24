package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.task.launch.TaskName;

/** The name of the session a task runs in: the shared one, or one of the task's own. */
final class TaskSessions {

  private TaskSessions() {}

  static String in(String base, boolean sharedView, String taskId) {
    return sharedView ? base : base + "-" + TaskName.slug(taskId);
  }
}
