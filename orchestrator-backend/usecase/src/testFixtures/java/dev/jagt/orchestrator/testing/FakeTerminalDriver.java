package dev.jagt.orchestrator.testing;

import dev.jagt.orchestrator.port.terminal.TerminalDriver;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class FakeTerminalDriver implements TerminalDriver {

  private final Set<String> open = new HashSet<>();
  private int opened;

  public int viewersOpened() {
    return opened;
  }

  @Override
  public void openViewer(List<String> attachCommand, String dedicatedTitle, Path tabCwd) {
    if (open.add(dedicatedTitle)) {
      opened++;
    }
  }

  @Override
  public void bringToFront() {}

  @Override
  public Revealed reveal(String dedicatedTitle) {
    return open.contains(dedicatedTitle) ? Revealed.WINDOW : Revealed.NOT_RUNNING;
  }

  @Override
  public void closeViewerWindow(String dedicatedTitle) {
    open.remove(dedicatedTitle);
  }
}
