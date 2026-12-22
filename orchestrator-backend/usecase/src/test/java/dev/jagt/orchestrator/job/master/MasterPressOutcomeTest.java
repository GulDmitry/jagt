package dev.jagt.orchestrator.job.master;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.Pressed;
import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.service.CommandService;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.service.turn.TurnMarks;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterPressOutcomeTest {

  private final CommandService commands = mock(CommandService.class);
  private final TaskStops stops = mock(TaskStops.class);

  @TempDir private Path root;

  @Test
  void countsVerbWhoseOutcomeIsNothingAsRefusedAndLogsItsMessageAsCause() {
    MasterPress press =
        new MasterPress(
            commands,
            mock(HumanPaths.class),
            stops,
            new TurnMarks(stateService().withRoot(root).build()));
    when(stops.moveDue("ABC-1")).thenReturn(true);
    when(commands.press("ABC-1", TaskAction.SHIP, null))
        .thenReturn(new Pressed("ship ABC-1: nothing to ship", Outcome.Kind.NOTHING));

    try (FakeLogCapture log = new FakeLogCapture(MasterPress.class)) {
      boolean pressed = press.execute("ABC-1", TaskAction.SHIP);

      assertThat(pressed).isFalse();
      assertThat(log.events())
          .anySatisfy(event -> {
            assertThat(event.getMessage()).isEqualTo("master press refused");
            assertThat(event.getKeyValuePairs())
                .extracting(pair -> pair.key + "=" + pair.value)
                .contains("cause=ship ABC-1: nothing to ship");
          });
    }
  }

  @Test
  void letsFaultOtherThanRefusalEscape() {
    MasterPress press =
        new MasterPress(
            commands,
            mock(HumanPaths.class),
            stops,
            new TurnMarks(stateService().withRoot(root).build()));
    when(stops.moveDue("ABC-1")).thenReturn(true);
    doThrow(new UncheckedIOException(new IOException("disk gone")))
        .when(commands)
        .press("ABC-1", TaskAction.DEPLOY, null);

    assertThatThrownBy(() -> press.execute("ABC-1", TaskAction.DEPLOY))
        .isInstanceOf(UncheckedIOException.class);
  }
}
