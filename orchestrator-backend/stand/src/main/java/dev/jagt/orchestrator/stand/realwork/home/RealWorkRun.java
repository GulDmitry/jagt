package dev.jagt.orchestrator.stand.realwork.home;

import dev.jagt.orchestrator.stand.FakeGlab;
import dev.jagt.orchestrator.stand.ServerHome;
import dev.jagt.orchestrator.stand.ServerRun;
import dev.jagt.orchestrator.stand.StandClock;
import dev.jagt.orchestrator.stand.StandFailure;
import dev.jagt.orchestrator.stand.StandHost;
import dev.jagt.orchestrator.stand.StandShell;
import dev.jagt.orchestrator.stand.realwork.RealWorkCase;
import dev.jagt.orchestrator.stand.realwork.RealWorkCase.Host;
import dev.jagt.orchestrator.stand.realwork.RealWorkCorpus;
import dev.jagt.orchestrator.stand.realwork.live.LiveHuman;
import dev.jagt.orchestrator.stand.realwork.live.LiveWatch;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import org.jspecify.annotations.Nullable;

/**
 * Runs one case of the corpus on one track and writes its record. A dry run ends once the scripted
 * session hands its work back and the projects' own commands answered; a live run ends as {@link
 * LiveWatch} says, and its record names what ended it.
 */
public final class RealWorkRun {

  private static final String SEEDS = "/realwork";
  private static final String DRY = "dry";
  private static final String READY = "REVIEW_PENDING";
  private static final String PLANNED = "PLAN_PENDING";
  private static final Duration OPENING = Duration.ofMinutes(2);
  private static final Duration LIVE = Duration.ofMinutes(40);

  private final RealWorkCase work;
  private final RunTrack track;
  private final boolean dry;
  private final ServerStart server;
  private final Clock clock;
  private final Consumer<Duration> pause;
  private final Duration limit;

  RealWorkRun(
      RealWorkCase work,
      RunTrack track,
      boolean dry,
      ServerStart server,
      Clock clock,
      Consumer<Duration> pause,
      Duration limit) {
    this.limit = limit;
    this.work = work;
    this.track = track;
    this.dry = dry;
    this.server = server;
    this.clock = clock;
    this.pause = pause;
  }

  /**
   * Arguments: the case id, the track, {@code dry} or {@code live}, the file the record goes to,
   * and optionally the live wall limit in minutes.
   */
  public static void main(String[] args) throws IOException, URISyntaxException {
    RealWorkCase work = RealWorkCorpus.shipped().caseNamed(args[0]);
    new RealWorkRun(
            work,
            RunTrack.named(args[1]),
            DRY.equals(args[2]),
            ServerRun::start,
            StandClock.clock(),
            StandClock::pause,
            args.length > 4 ? Duration.ofMinutes(Long.parseLong(args[4])) : LIVE)
        .writeTo(Path.of(args[3]).toAbsolutePath());
  }

  public void writeTo(Path record) throws IOException, URISyntaxException {
    Path folder = Files.createDirectories(Objects.requireNonNull(record.getParent()));
    Ran ran = record(folder);
    Files.writeString(record, ran.record().text());
    if (ran.failure().isPresent()) {
      throw new StandFailure(ran.failure().get());
    }
  }

  private Ran record(Path folder) throws IOException, URISyntaxException {
    URL seeds = RealWorkRun.class.getResource(SEEDS);
    if (seeds == null) {
      throw new StandFailure(SEEDS + " is not on the stand's classpath");
    }
    String scenario = "realwork-" + work.id() + "-" + track.id();
    try (StandHost host = glabHost(folder.resolve(scenario));
        ServerRun run =
            server.start(
                scenario,
                new RealWorkHome(
                    work, track, dry, Path.of(seeds.toURI()), host == null ? 0 : host.port()))) {
      List<String> observed = new ArrayList<>();
      run.board().run("intake");
      if (dry) {
        if (work.opensTask()) {
          open(run);
        }
        if (work.host() == Host.GITLAB) {
          observed.addAll(relayed(run));
        }
        observed.addAll(
            new FixtureProof(StandShell::run, run.root(), freePort()).answers(work.projects()));
        observed.addAll(
            new BoardReads(run.board().state())
                .documents(task -> run.board().probe().text("/api/tasks/files?task=" + task)));
      } else {
        LiveHuman human = new LiveHuman(run.board(), work.expects().human(), observed::add);
        observed.add(
            new LiveWatch(run.board(), human, clock, pause)
                .until(run.root().resolve("finish"), limit));
      }
      observed.addAll(new BoardReads(run.board().state()).lines());
      Optional<String> failure = Optional.empty();
      if (dry) {
        DryEnd end = new DryEnd(work);
        failure = end.failure(observed);
        end.reported(observed).ifPresent(observed::add);
      }
      if (failure.isEmpty()) {
        run.passed();
      }
      return new Ran(new RealWorkRecord(work, track, observed), failure);
    }
  }

  private void open(ServerRun run) {
    try {
      await(() -> statuses(run).containsValue(PLANNED), OPENING, "no task reached " + PLANNED);
      statuses(run).keySet().forEach(task -> run.board().press(task, "approve-plan"));
      await(() -> statuses(run).containsValue(READY), OPENING, "no task reached " + READY);
    } catch (StandFailure failure) {
      if (work.expects().red().isEmpty()) {
        throw failure;
      }
    }
  }

  private @Nullable StandHost glabHost(Path directory) throws IOException {
    return work.host() == Host.GITLAB
        ? StandHost.listen(directory, InetAddress.getByAddress(new byte[4])).start()
        : null;
  }

  private List<String> relayed(ServerRun run) {
    run.board().run("autoreview");
    String job = FakeGlab.CHILD_JOB;
    String thread = FakeGlab.OPEN_THREAD;
    Path heard = new HomePaths(run.root()).heard();
    try {
      await(() -> heard(heard).contains(job), OPENING, "the session heard no failing job " + job);
      await(() -> heard(heard).contains(thread), OPENING, "the session heard no open thread");
    } catch (StandFailure silent) {
      throw new StandFailure(
          "the session heard no failing job "
              + job
              + " or no open thread; it heard: "
              + heard(heard),
          silent);
    }
    return List.of("the session heard the failing job " + job, "the session heard the thread");
  }

  private static String heard(Path file) {
    try {
      return Files.exists(file) ? Files.readString(file) : "";
    } catch (IOException e) {
      throw new StandFailure("cannot read " + file, e);
    }
  }

  private static Map<String, String> statuses(ServerRun run) {
    return new BoardReads(run.board().state()).statuses();
  }

  private void await(Check done, Duration limit, String otherwise) {
    Instant deadline = clock.instant().plus(limit);
    while (!done.holds()) {
      if (clock.instant().isAfter(deadline)) {
        throw new StandFailure(otherwise + " within " + limit);
      }
      pause.accept(Duration.ofSeconds(1));
    }
  }

  private static int freePort() throws IOException {
    try (ServerSocket socket = new ServerSocket(0)) {
      return socket.getLocalPort();
    }
  }

  @FunctionalInterface
  interface ServerStart {
    ServerRun start(String scenario, ServerHome home) throws IOException;
  }

  @FunctionalInterface
  private interface Check {
    boolean holds();
  }

  private record Ran(RealWorkRecord record, Optional<String> failure) {}
}
