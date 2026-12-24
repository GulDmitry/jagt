package dev.jagt.orchestrator.adapter.linux;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.terminal.TerminalDriver;
import dev.jagt.orchestrator.port.terminal.TerminalDriver.Revealed;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

abstract class LinuxKittyTerminalDriverContractTest {

  private static final List<String> ATTACH = List.of("tmux", "attach", "-t", "agents");

  abstract TerminalDriver terminal();

  abstract int viewersOpened();

  @Test
  void isPresent() {
    assertThat(terminal().present()).isTrue();
  }

  @Test
  void revealsNothingWhereNoViewerIsOpen() {
    assertThat(terminal().reveal("agents")).isEqualTo(Revealed.NOT_RUNNING);
  }

  @Test
  void revealsTheWindowOfAnOpenedViewer() {
    terminal().openViewer(ATTACH, "agents", Path.of("/work/tree"));

    assertThat(terminal().reveal("agents")).isEqualTo(Revealed.WINDOW);
  }

  @Test
  void opensOneViewerWhenTheSameTitleIsOpenedTwiceInSuccession() {
    terminal().openViewer(ATTACH, "agents", Path.of("/work/tree"));
    terminal().openViewer(ATTACH, "agents", Path.of("/work/tree"));

    assertThat(viewersOpened()).isEqualTo(1);
  }

  @Test
  void revealsNothingOnceItsViewerWindowIsClosed() {
    terminal().openViewer(ATTACH, "agents", Path.of("/work/tree"));

    terminal().closeViewerWindow("agents");

    assertThat(terminal().reveal("agents")).isEqualTo(Revealed.NOT_RUNNING);
  }
}
