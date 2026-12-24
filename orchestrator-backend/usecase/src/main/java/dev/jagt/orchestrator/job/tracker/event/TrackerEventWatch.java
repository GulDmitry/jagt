package dev.jagt.orchestrator.job.tracker.event;

import dev.jagt.orchestrator.port.StateEvents.StateWritten;
import dev.jagt.orchestrator.port.TrackerWorkflow;
import dev.jagt.orchestrator.service.ConfigFile.TrackerConfig;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.TrackerEventConfig;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.ticket.TrackerEvent;
import dev.jagt.orchestrator.task.ticket.TrackerEventWrite;
import dev.jagt.orchestrator.task.ticket.TrackerWrite;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Fires the configured events of the tasks named after a tracker item, each on the state write that
 * reached it. A task that was never in the previous state has just been taken.
 */
@Component
@RequiredArgsConstructor
public class TrackerEventWatch {

  private final ConfigService configService;
  private final TrackerWorkflow workflow;
  private final TrackerPosts posts;

  @EventListener
  void observe(StateWritten written) {
    TrackerConfig tracker = configService.load().tracker();
    if (tracker.events() == null || tracker.events().isEmpty()) {
      return;
    }
    written
        .tasks()
        .forEach((taskId, task) -> {
          if (workflow.isItemKey(taskId)) {
            TrackerEdges.reached(written.previous().get(taskId), task)
                .forEach(event -> fire(tracker, taskId, event, task));
          }
        });
    written
        .previous()
        .forEach((taskId, task) -> {
          if (!written.tasks().containsKey(taskId)
              && workflow.isItemKey(taskId)
              && TrackerEdges.finished(task)) {
            finish(tracker, taskId, task);
          }
        });
  }

  private void fire(TrackerConfig tracker, String taskId, TrackerEvent event, TaskState task) {
    TrackerEventConfig.of(tracker, event)
        .ifPresent(configured ->
            posts.keep(taskId, event, configured.mode(), rendered(configured, taskId, task)));
  }

  private void finish(TrackerConfig tracker, String taskId, TaskState task) {
    TrackerEventConfig.of(tracker, TrackerEvent.DONE)
        .filter(configured -> configured.mode() == TrackerEventWrite.Mode.POST)
        .ifPresent(configured -> posts.sendUnkept(taskId, rendered(configured, taskId, task)));
  }

  private static TrackerWrite rendered(
      TrackerEventWrite configured, String taskId, TaskState task) {
    String link = task.placement().mrUrl();
    return configured
        .write()
        .rendered(
            taskId,
            link == null ? "" : link,
            task.work().stop() == null ? "" : task.work().stop().evidence());
  }
}
