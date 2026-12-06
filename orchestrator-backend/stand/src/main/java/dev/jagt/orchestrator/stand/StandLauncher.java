package dev.jagt.orchestrator.stand;

import dev.jagt.orchestrator.adapter.host.SystemHost;
import java.io.IOException;
import java.net.InetAddress;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

final class StandLauncher {

  private final StandEngine engine;
  private final StandTeardown teardown;
  private final Place place;
  private final Function<Path, Optional<Process>> awake;
  private final Duration poll;

  StandLauncher(
      StandEngine engine,
      StandTeardown teardown,
      Place place,
      Function<Path, Optional<Process>> awake,
      Duration poll) {
    this.engine = engine;
    this.teardown = teardown;
    this.place = place;
    this.awake = awake;
    this.poll = poll;
  }

  static StandLauncher standard() {
    Duration poll = Duration.ofSeconds(1);
    StandConsole console = new StandConsole(System.out);
    return new StandLauncher(
        StandEngine.configured(console),
        new StandTeardown(StandArchive.standard(console), StandSlots.LIVE, console, poll),
        new Place(
            Path.of(StandInputs.of("stand.base", new SystemHost().temp().toString())),
            Path.of(StandInputs.of("stand.repo", "../.."))),
        new WakeLock(console, new SystemHost())::holdAwake,
        poll);
  }

  // compensates whatever failed, then rethrows it unchanged
  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  StandRun start(String scenario, StandMode mode, @Nullable Path replayed, StandConfig.Posts posts)
      throws IOException {
    teardown.take();
    try {
      return begin(scenario, mode, replayed, posts);
    } catch (IOException | RuntimeException e) {
      teardown.release();
      throw e;
    }
  }

  // whatever a launch step throws, the stand is torn down and the run marked failed, then rethrown
  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  private StandRun begin(
      String scenario, StandMode mode, @Nullable Path replayed, StandConfig.Posts posts)
      throws IOException {
    requireReady(scenario, replayed, posts);
    Path root = place.newRoot();
    boolean container = engine.topology().image();
    StandMarker marker =
        engine.topology().mark(StandMarker.started(scenario + "/" + mode.id()), root).writeTo(root);
    Files.createDirectories(root.resolve("tmux"));
    Files.createDirectories(root.resolve("home"));
    StandProject project = StandProject.create(root);
    String loopback = InetAddress.getLoopbackAddress().getHostAddress();
    String reach = container ? "host.docker.internal" : loopback;
    StandHost host =
        StandHost.listen(
                root.resolve("host"),
                container
                    ? InetAddress.getByAddress(new byte[4])
                    : InetAddress.getLoopbackAddress())
            .start();
    try {
      int port = engine.topology().hostPort();
      String password = container ? UUID.randomUUID().toString() : "";
      StandConfig.Target target = target(container, root, host, reach, project, port);
      StandConfig.write(
          place.repo(),
          root,
          target,
          root.getFileName().toString(),
          mode,
          replay(replayed, root, host, reach, project, posts));
      if (container) {
        Files.writeString(
            root.resolve("password-hash"), new BCryptPasswordEncoder().encode(password));
        StandShell.run(root, List.of("chmod", "-R", "a+rwX", root.toString()));
      }
      JagtEngine jagt = engine.start(root, port, password);
      return new StandRun(
          new StandSite(root, project, host, awake.apply(root)),
          marker.withJagt(jagt.inspection().pid(), jagt.port()).writeTo(root),
          mode,
          jagt,
          replayed,
          teardown,
          poll);
    } catch (RuntimeException e) {
      host.close();
      StandShell.killTmux(root);
      marker.withOutcome(StandMarker.FAILED).writeTo(root);
      throw new StandFailure(
          "stand run "
              + scenario
              + " did not start; kept "
              + root
              + ", evidence in "
              + evidence(root, scenario + "/" + mode.id()),
          e);
    }
  }

  private void requireReady(String scenario, @Nullable Path replayed, StandConfig.Posts posts) {
    engine.preconditions().ready();
    engine.preconditions().needsRoot(scenario);
    if (posts != StandConfig.Posts.NONE) {
      engine.preconditions().needsHost(scenario);
    }
    if (replayed == null) {
      engine.preconditions().needsCredential();
    }
  }

  private StandConfig.Target target(
      boolean container, Path root, StandHost host, String reach, StandProject project, int port) {
    return container
        ? StandConfig.Target.container(
            root,
            host.mcpUrl(reach),
            "http://"
                + InetAddress.getLoopbackAddress().getHostAddress()
                + ":"
                + engine.topology().publicPort(port))
        : StandConfig.Target.local(project.repo(), host.mcpUrl(reach));
  }

  private StandConfig.@Nullable Replay replay(
      @Nullable Path replayed,
      Path root,
      StandHost host,
      String reach,
      StandProject project,
      StandConfig.Posts posts)
      throws IOException {
    if (replayed == null) {
      return null;
    }
    return new StandConfig.Replay(
        placed(root, replayed, host.appUrl(reach)),
        host.appUrl(reach),
        posts == StandConfig.Posts.NONE
            ? null
            : new StandConfig.Reviews(host.baseUrl(), project.origin(), posts));
  }

  // compensates whatever failed, then rethrows it unchanged
  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  ServerRun server(String scenario) throws IOException {
    teardown.take();
    try {
      return beginServer(scenario);
    } catch (IOException | RuntimeException e) {
      teardown.release();
      throw e;
    }
  }

  // whatever a launch step throws, the run is marked failed, then rethrown
  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  private ServerRun beginServer(String scenario) throws IOException {
    engine.preconditions().ready();
    Path root = place.newRoot();
    StandMarker marker = engine.topology().mark(StandMarker.started(scenario), root).writeTo(root);
    try {
      int port = engine.topology().hostPort();
      String password = UUID.randomUUID().toString();
      ServerFixtures.write(
          place.repo(),
          new ServerFixtures.Where(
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
    } catch (RuntimeException e) {
      marker.withOutcome(StandMarker.FAILED).writeTo(root);
      throw new StandFailure(
          "server run "
              + scenario
              + " did not start; kept "
              + root
              + ", evidence in "
              + evidence(root, scenario),
          e);
    }
  }

  private static Path evidence(Path root, String scenario) {
    return StandEvidence.target(root, scenario, StandEvidence.DIR.toAbsolutePath());
  }

  private static Path placed(Path root, Path recording, String appUrl) throws IOException {
    return Files.writeString(
        root.resolve("recording.jsonl"), Files.readString(recording).replace("{app}", appUrl));
  }

  record Place(Path base, Path repo) {

    Path newRoot() throws IOException {
      String prefix = StandRoots.PREFIX + ProcessHandle.current().pid() + "-";
      Files.createDirectories(base);
      long run = StandClock.now().toEpochMilli();
      while (!created(base.resolve(prefix + run))) {
        run++;
      }
      return base.resolve(prefix + run).toRealPath();
    }

    private static boolean created(Path root) throws IOException {
      try {
        Files.createDirectory(root);
        return true;
      } catch (FileAlreadyExistsException _) {
        return false;
      }
    }
  }
}
