package dev.jagt.orchestrator.testing;

import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.port.terminal.EditorDriver;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class FakeEditorDriver implements EditorDriver {

  private static final String NO_DIFF = "no diff command is set";

  private final boolean diffCommandSet;
  private final List<String> launched = new ArrayList<>();

  private FakeEditorDriver(boolean diffCommandSet) {
    this.diffCommandSet = diffCommandSet;
  }

  public static FakeEditorDriver diffing() {
    return new FakeEditorDriver(true);
  }

  public static FakeEditorDriver opening() {
    return new FakeEditorDriver(false);
  }

  public List<String> launched() {
    return launched;
  }

  @Override
  public Optional<String> diffRefusal() {
    return diffCommandSet ? Optional.empty() : Optional.of(NO_DIFF);
  }

  @Override
  public void open(Path path) {
    launched.add(path.toString());
  }

  @Override
  public void openDiff(Path left, Path right) {
    if (!diffCommandSet) {
      throw new PortFailure(NO_DIFF);
    }
    launched.add(left.toString());
    launched.add(right.toString());
  }
}
