package dev.jagt.orchestrator.capability.session;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.terminal.TerminalDriver;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class FocusCapabilityTest {

  private final TaskViewer viewer = mock(TaskViewer.class);
  private final TerminalDriver terminal = mock(TerminalDriver.class);

  @Test
  void answersWithWhatTheViewerSaidItDid() {
    when(viewer.focus("ABC-1")).thenReturn("Focused tab 'ABC-1'");

    assertThat(new FocusCapability(viewer, terminal).run("ABC-1").message())
        .isEqualTo("Focused tab 'ABC-1'");
  }

  @Test
  @Tag("scenario:platform/no-terminal")
  void isOfferedOnlyWhereTerminalIsChosen() {
    when(terminal.present()).thenReturn(true, false);

    assertThat(new FocusCapability(viewer, terminal).offered()).isTrue();
    assertThat(new FocusCapability(viewer, terminal).offered()).isFalse();
  }
}
