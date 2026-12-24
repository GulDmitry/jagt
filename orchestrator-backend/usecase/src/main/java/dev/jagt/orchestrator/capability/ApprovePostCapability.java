package dev.jagt.orchestrator.capability;

import dev.jagt.orchestrator.flow.TaskReducer;
import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.capability.TaskCapability;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.ticket.TrackerPost;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ApprovePostCapability implements TaskCapability {

  private final StateService state;

  @Override
  public TaskAction action() {
    return TaskAction.APPROVE_POST;
  }

  @Override
  public Outcome run(String taskId) {
    state.reduce(taskId, ApprovePostCapability::approved);
    return Outcome.ok("approve-post " + taskId + ": its tracker writes are approved and sent next");
  }

  private static TaskState approved(TaskReducer reducer, TaskState task) {
    TaskState moved = task;
    for (TrackerPost post : task.ticket().trackerPosts()) {
      if (post.state() == TrackerPost.State.DRAFT) {
        moved = reducer.records().trackerPostMoved(moved, post.event(), TrackerPost.State.APPROVED);
      }
    }
    return moved;
  }
}
