package dev.jagt.orchestrator.stand;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

final class ProcessStartup {

  private static final int REBINDS = 3;
  private static final String IN_USE = "already in use";

  private final Path root;
  private final int port;
  private final StandBoard board;
  private final JagtProcess.Launcher launcher;
  private final Duration startup;
  private final StandConsole console;
  private @Nullable Process process;
  private int rebinds;

  ProcessStartup(
      Path root,
      int port,
      StandBoard board,
      JagtProcess.Launcher launcher,
      Duration startup,
      StandConsole console) {
    this.root = root;
    this.port = port;
    this.board = board;
    this.launcher = launcher;
    this.startup = startup;
    this.console = console;
  }

  void begin() {
    launch();
    awaitReady();
  }

  void stop() {
    StandShell.stopTree(running().toHandle());
  }

  void close() {
    if (process != null) {
      StandShell.stopTree(process.toHandle());
    }
    launcher.close();
  }

  Process running() {
    return Objects.requireNonNull(process, "jagt is not launched");
  }

  private void launch() {
    try {
      process = launcher.launch(root, port);
    } catch (IOException e) {
      throw new StandFailure("cannot launch " + JarLauncher.JAR + " under " + root, e);
    }
  }

  private boolean rebound() {
    if (rebinds >= REBINDS || !addressInUse()) {
      return false;
    }
    rebinds++;
    console.line(
        "WARN event=stand-port-in-use-retry port="
            + port
            + " attempt="
            + rebinds
            + " root="
            + root);
    launch();
    return true;
  }

  private boolean addressInUse() {
    Path out = root.resolve("jagt.out");
    try {
      return Files.isRegularFile(out) && Files.readString(out).contains(IN_USE);
    } catch (IOException _) {
      return false;
    }
  }

  private void awaitReady() {
    Instant deadline = StandClock.now().plus(startup);
    while (!board.ready()) {
      if (StandClock.now().isAfter(deadline) || (!running().isAlive() && !rebound())) {
        close();
        throw new StandFailure(
            "jagt did not come up on port " + port + "; read " + root.resolve("jagt.out"));
      }
      StandClock.pause(Duration.ofSeconds(1));
    }
  }
}
