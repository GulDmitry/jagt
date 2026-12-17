package dev.jagt.orchestrator.board;

import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.Pressed;
import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.service.CommandService;

final class FocusPressModel {

  private FocusPressModel() {}

  static void answers(CommandService commands) {
    when(commands.press("ABC-1", TaskAction.FOCUS, null))
        .thenReturn(new Pressed("Focused ABC-1 — its window is in front.", Outcome.Kind.OK));
  }
}
