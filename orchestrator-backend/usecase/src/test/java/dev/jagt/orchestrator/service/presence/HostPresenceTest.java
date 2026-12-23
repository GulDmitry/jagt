package dev.jagt.orchestrator.service.presence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.port.terminal.EditorDriver;
import dev.jagt.orchestrator.port.terminal.TerminalDriver;
import org.junit.jupiter.api.Test;

class HostPresenceTest {

  private final TerminalDriver terminal = mock(TerminalDriver.class);
  private final EditorDriver editor = mock(EditorDriver.class);

  @Test
  void reportsEachPieceTheMachineChose() {
    when(terminal.present()).thenReturn(false);
    when(editor.present()).thenReturn(true);

    assertThat(new HostPresence(terminal, editor).host()).isEqualTo(new Facts.Host(false, true));
  }
}
