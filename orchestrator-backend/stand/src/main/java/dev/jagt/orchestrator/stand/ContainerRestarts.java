package dev.jagt.orchestrator.stand;

import java.nio.file.Path;
import java.time.Duration;

final class ContainerRestarts {

  private final Path root;
  private final ComposeProject compose;
  private final Duration startup;
  private final Runnable close;

  ContainerRestarts(Path root, ComposeProject compose, Duration startup, Runnable close) {
    this.root = root;
    this.compose = compose;
    this.startup = startup;
    this.close = close;
  }

  void apply(Restart how, StandBoard board, int port) {
    switch (how) {
      case JVM -> killJvm(board, port);
      case UNIT -> replace(compose.run("restart"), "restart");
      default -> upgrade();
    }
  }

  private void killJvm(StandBoard board, int port) {
    StandShell.Result killed = compose.exec("pkill", "-f", UnitInspection.JAR);
    if (killed.exit() != 0) {
      throw new StandFailure("jagt's JVM was not running in its container: " + killed.output());
    }
    if (!BoardWait.down(board, startup)) {
      close.run();
      throw new StandFailure(
          "jagt did not stop on port " + port + "; read " + root.resolve("jagt.out"));
    }
  }

  private void upgrade() {
    replace(compose.tag(ComposeProject.IMAGE, ComposeProject.NEXT), "tag the new image");
    compose.use(ComposeProject.NEXT);
    replace(compose.run("up", "-d", "--wait", "--pull", "never"), "start the new image");
  }

  private void replace(StandShell.Result result, String what) {
    if (result.exit() != 0) {
      close.run();
      throw new StandFailure("jagt's container did not " + what + ": " + result.output());
    }
  }
}
