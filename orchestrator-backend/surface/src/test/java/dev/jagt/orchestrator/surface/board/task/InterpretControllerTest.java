package dev.jagt.orchestrator.surface.board.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;

class InterpretControllerTest {

  private final NaturalLanguageDispatch naturalLanguage = mock(NaturalLanguageDispatch.class);
  private final InterpretController api = new InterpretController(naturalLanguage);

  @Test
  void passesPaletteTextToTheDispatcherAndReturnsItsAnswerUnchanged() {
    when(naturalLanguage.interpret("ship the login task"))
        .thenReturn("understood as `ship a2` — ship a2: pushed");

    assertThat(api.interpret(new InterpretController.InterpretRequest("ship the login task")))
        .isEqualTo(
            TaskCommandsController.ActionResult.global(
                "understood as `ship a2` — ship a2: pushed"));
  }
}
