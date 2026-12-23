package dev.jagt.orchestrator.capability.code;

import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.capability.TaskCapability;
import dev.jagt.orchestrator.port.terminal.EditorDriver;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DiffCapability implements TaskCapability {

  private final CodeLauncher ide;
  private final EditorDriver editor;

  @Override
  public TaskAction action() {
    return TaskAction.DIFF;
  }

  @Override
  public boolean offered() {
    return editor.present();
  }

  @Override
  public Outcome run(String taskId) {
    Optional<String> refusal = editor.diffRefusal();
    if (refusal.isPresent()) {
      return Outcome.nothing(refusal.get());
    }
    return Outcome.ok(ide.open(taskId, CodeLauncher.Mode.DIFF));
  }
}
