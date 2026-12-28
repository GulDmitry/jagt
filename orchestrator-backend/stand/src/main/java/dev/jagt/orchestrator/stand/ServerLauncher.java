package dev.jagt.orchestrator.stand;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

/** Starts jagt on a home written under a fresh root, behind a password of the run's own. */
final class ServerLauncher {

  private final StandEngine engine;
  private final StandTeardown teardown;
  private final StandLauncher.Place place;

  ServerLauncher(StandEngine engine, StandTeardown teardown, StandLauncher.Place place) {
    this.engine = engine;
    this.teardown = teardown;
    this.place = place;
  }

  ServerRun server(String scenario, ServerHome home) throws IOException {
    teardown.take();
    boolean begun = false;
    try {
      ServerRun run = begin(scenario, home);
      begun = true;
      return run;
    } finally {
      if (!begun) {
        teardown.release();
      }
    }
  }

  private ServerRun begin(String scenario, ServerHome home) throws IOException {
    engine.preconditions().ready();
    Path root = place.newRoot();
    StandMarker marker = engine.topology().mark(StandMarker.started(scenario), root).writeTo(root);
    try {
      int port = engine.topology().hostPort();
      String password = UUID.randomUUID().toString();
      home.write(
          place.repo(),
          new ServerHome.Place(
              root,
              engine.topology().inside(root),
              engine.topology().insidePort(port),
              engine.topology().image()),
          password);
      Files.createDirectories(root.resolve("tmux"));
      Files.createDirectories(root.resolve("home"));
      StandShell.run(root, List.of("chmod", "-R", "a+rwX", root.toString()));
      JagtEngine jagt = engine.start(root, port, password);
      return new ServerRun(
          root,
          marker.withJagt(jagt.inspection().pid(), jagt.port()).writeTo(root),
          jagt,
          teardown);
    } catch (StandFailure | UncheckedIOException e) {
      marker.withOutcome(StandMarker.FAILED).writeTo(root);
      throw new StandFailure(
          "server run "
              + scenario
              + " did not start; kept "
              + root
              + ", evidence in "
              + StandEvidence.target(root, scenario, StandEvidence.DIR.toAbsolutePath()),
          e);
    }
  }
}
