package dev.jagt.orchestrator.job.fault;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.testing.FakeClock;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.SplittableRandom;
import java.util.stream.Stream;

/**
 * One task over a state file, the real jobs and fact writers that move it, and every port they
 * reach faked: a schedule of faults is played as written, a tick running each job once, and a
 * restart rebuilds every service over the same file. A port asked for what no schedule set up
 * throws {@link UnscriptedCallModel}.
 */
public final class FakeFaultWorld implements AutoCloseable {

  private static final int SETTLING_TICKS = 6;

  private final Path root;
  private final FaultSceneModel scene;
  private final FaultPortsModel ports = new FaultPortsModel();
  private final FaultStandingModel standing;
  private final FaultPlayModel play;
  private final FaultInvariantsModel invariants;

  public FakeFaultWorld(long seed) {
    FakeClock clock = new FakeClock();
    clock.advance(Duration.ofMinutes(Math.floorMod(seed, 1_440)));
    scene =
        new FaultSceneModel(
            clock,
            FaultTaskModel.standard(),
            new FaultTraceModel(clock),
            new FaultChecksModel(),
            new FaultWindowModel(),
            new FaultDeployModel(),
            new FaultOutsideModel());
    try {
      root = Files.createTempDirectory("jagt-faults");
    } catch (IOException e) {
      throw new UncheckedIOException("cannot make the root for seed " + seed, e);
    }
    FaultServicesModel services = new FaultServicesModel(root, scene, ports);
    standing = new FaultStandingModel(services, scene);
    new FaultAnswersModel(scene, ports, services, standing);
    StateService state = stateService().withRoot(root).build();
    state.putTask(
        scene.task().id(),
        TaskStateBuilder.of(
                scene.task().project(), root.resolve("wt").toString(), TaskStatus.CI_POLLING)
            .repos(
                List.of(
                    TaskRepo.of(scene.task().project(), root.resolve("wt").toString())
                        .withMrUrl(scene.task().request())))
            .standing(sb -> sb.lastActiveAt(scene.trace().startedAt()))
            .round(rb -> rb.autoReview(true))
            .build());
    services.begin(state);
    Duration tick = Duration.ofSeconds(120 + new SplittableRandom(seed).nextInt(120));
    play =
        new FaultPlayModel(
            scene, services, new FaultTicksModel(scene, services, ports, tick), standing);
    invariants = new FaultInvariantsModel(scene, standing);
  }

  public void run(List<FaultEventModel> schedule) {
    schedule.forEach(play::play);
  }

  /** Each step played in order, the invariants asked after every one. */
  public void runChecked(List<FaultEventModel> steps) {
    steps.forEach(step -> {
      play.play(step);
      invariants.afterStep(step);
    });
  }

  public List<String> breaches() {
    return invariants.breaches();
  }

  /** Each fault followed by a tick, then green checks and ticks enough for every step to land. */
  public void runSettling(List<FaultEventModel> faults) {
    faults.forEach(fault -> {
      play.play(fault);
      play.play(FaultEventModel.TICK);
    });
    play.play(FaultEventModel.GREEN);
    Stream.generate(() -> FaultEventModel.TICK).limit(SETTLING_TICKS).forEach(play::play);
  }

  public String outcome() {
    return standing.outcome();
  }

  /** A verb pressed twice on one arrival, or a point posted twice for one key, was told twice. */
  public List<String> toldTwice() {
    return scene.trace().toldTwice();
  }

  public List<String> failures() {
    return scene.trace().failures();
  }

  /** Each task the reconcile job found stuck, as its line of {@code stuck.jsonl}. */
  public List<String> stuck() {
    Path file = root.resolve("stuck.jsonl");
    try {
      return Files.isRegularFile(file) ? Files.readAllLines(file) : List.of();
    } catch (IOException e) {
      throw new UncheckedIOException("cannot read " + file, e);
    }
  }

  public List<String> trace() {
    return scene.trace().lines();
  }

  public String told(String schedule) {
    return scene.trace().told(scene.task().id(), schedule);
  }

  @Override
  public void close() {
    // A fake whose answers reach back to it is never collected until it is cleared.
    ports.close();
    invariants.close();
    try (Stream<Path> files = Files.walk(root)) {
      files.sorted(Comparator.reverseOrder()).forEach(file -> file.toFile().delete());
    } catch (IOException e) {
      throw new UncheckedIOException("cannot walk " + root, e);
    }
  }
}
