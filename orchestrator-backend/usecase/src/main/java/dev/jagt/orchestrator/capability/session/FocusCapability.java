package dev.jagt.orchestrator.capability.session;

import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.capability.TaskCapability;
import dev.jagt.orchestrator.port.terminal.TerminalDriver;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class FocusCapability implements TaskCapability {

  private final TaskViewer viewer;
  private final TerminalDriver terminal;

  @Override
  public TaskAction action() {
    return TaskAction.FOCUS;
  }

  @Override
  public boolean offered() {
    return terminal.present();
  }

  @Override
  public Outcome run(String taskId) {
    return Outcome.ok(viewer.focus(taskId));
  }
}
