package dev.jagt.orchestrator.stand;

import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;

public final class JagtContainer implements JagtEngine {

  private static final Duration STARTUP = Duration.ofMinutes(5);
  private static final int BOARD_PORT = 8290;

  private final Path root;
  private final boolean dynamicPort;
  private int port;
  private StandBoard board;
  private final ComposeProject compose;
  private final ContainerInspection inspection;
  private final ContainerRestarts restarts;
  private final Duration startup;

  public JagtContainer(
      Path root,
      int port,
      StandBoard board,
      StandShell.Runner shell,
      Map<String, String> env,
      Duration startup) {
    this.root = root;
    this.dynamicPort = port == 0;
    this.port = port;
    this.board = board;
    this.compose = new ComposeProject(root, shell, env);
    this.inspection = new ContainerInspection(root, compose);
    this.restarts = new ContainerRestarts(root, compose, startup, this::close);
    this.startup = startup;
  }

  public static JagtContainer start(
      Path root, int port, StandBoard board, Map<String, String> env) {
    return new JagtContainer(root, port, board, StandShell::run, env, STARTUP).up();
  }

  public JagtContainer up() {
    StandShell.Result prepared = inspection.prepareData();
    if (prepared.exit() != 0) {
      close();
      throw new StandFailure(
          "jagt's data volume was not prepared under " + root + ": " + prepared.output());
    }
    StandShell.Result up = compose.run("up", "-d", "--wait", "--pull", "never");
    if (up.exit() != 0) {
      close();
      throw new StandFailure("jagt's container did not start under " + root + ": " + up.output());
    }
    return awaitReady();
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
    inspection.logs();
    RunOutputs.keep(root);
    restarts.apply(how, board, port);
    return awaitReady();
  }

  @Override
  public void terminate() {
    StandShell.Result killed = compose.run("kill", "-s", "TERM", "jagt");
    if (killed.exit() != 0) {
      throw new StandFailure("jagt's container did not take SIGTERM: " + killed.output());
    }
    if (!BoardWait.until(
        () -> compose.run("ps", "--status", "running", "-q").output().isBlank(), startup)) {
      close();
      throw new StandFailure("jagt's container did not exit after SIGTERM; read " + root);
    }
  }

  @Override
  public void close() {
    inspection.logs();
    inspection.harvest();
    compose.run("down", "-v", "--remove-orphans");
  }

  private JagtContainer awaitReady() {
    adoptPublishedPort();
    if (!BoardWait.up(board, startup, () -> {})) {
      close();
      throw new StandFailure(
          "jagt did not come up on port " + port + "; read " + root.resolve("jagt.out"));
    }
    return this;
  }

  private void adoptPublishedPort() {
    if (!dynamicPort) {
      return;
    }
    StandShell.Result published = compose.run("port", "jagt", Integer.toString(BOARD_PORT));
    int chosen = ComposeProject.publishedPort(published.output());
    if (published.exit() != 0 || chosen == 0) {
      close();
      throw new StandFailure(
          "jagt's container published no host port under " + root + ": " + published.output());
    }
    port = chosen;
    board = board.at(chosen);
  }
}
