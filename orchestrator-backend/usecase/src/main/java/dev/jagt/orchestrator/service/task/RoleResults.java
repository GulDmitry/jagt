package dev.jagt.orchestrator.service.task;

import dev.jagt.orchestrator.flow.view.TaskView;
import dev.jagt.orchestrator.task.TaskState;
import java.util.List;

/** What each enabled model role's last check found on a task's deploy tip. */
@FunctionalInterface
public interface RoleResults {

  List<TaskView.RoleResult> of(String taskId, TaskState task);
}
