package dev.jagt.orchestrator.stand;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import org.opentest4j.TestAbortedException;

public final class JagtProcess implements JagtEngine {

  private static final Duration STARTUP = Duration.ofMinutes(5);

  private final Path root;
  private final int port;
  private final StandBoard board;
  private final ProcessStartup process;
  private final ProcessInspection inspection;

  public JagtProcess(
      Path root,
      int port,
      StandBoard board,
      Launcher launcher,
      Duration startup,
      StandConsole console) {
    this.root = root;
    this.port = port;
    this.board = board;
    this.process = new ProcessStartup(root, port, board, launcher, startup, console);
    this.inspection = new ProcessInspection(root, process);
  }

  public static JagtProcess start(Path root, int port, StandBoard board, StandConsole console) {
    return new JagtProcess(root, port, board, new JarLauncher(), STARTUP, console).begin();
  }

  public JagtProcess begin() {
    process.begin();
    return this;
  }

  @Override
  public int port() {
    return port;
  }

  @Override
  public StandBoard board() {
    return board;
  }

  @Override
  public JagtInspection inspection() {
    return inspection;
  }

  @Override
  public JagtEngine restart(Restart how) {
    if (how == Restart.UPGRADE) {
      throw new TestAbortedException(
          "the host engine runs a jar under " + root + ", so it has no image to upgrade");
    }
    process.stop();
    if (how == Restart.UNIT) {
      StandShell.killTmux(root);
    }
    RunOutputs.keep(root);
    return begin();
  }

  @Override
  public void terminate() {
    process.stop();
  }

  @Override
  public void close() {
    process.close();
  }

  @FunctionalInterface
  public interface Launcher extends AutoCloseable {
    Process launch(Path root, int port) throws IOException;

    @Override
    default void close() {}
  }
}
