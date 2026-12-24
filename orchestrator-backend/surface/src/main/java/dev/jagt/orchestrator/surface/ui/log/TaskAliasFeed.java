package dev.jagt.orchestrator.surface.ui.log;

import dev.jagt.orchestrator.port.StateEvents.StateWritten;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class TaskAliasFeed {

  private final StateService stateService;

  @EventListener({ApplicationReadyEvent.class, StateWritten.class})
  void remember(Object event) {
    remember(event instanceof StateWritten written ? written.tasks() : stateService.tasks());
  }

  private static void remember(Map<String, TaskState> tasks) {
    tasks.forEach((id, task) -> {
      if (task.ticket().alias() != null) {
        TaskAliasLogFilter.remember(id, task.ticket().alias());
      }
    });
  }
}
