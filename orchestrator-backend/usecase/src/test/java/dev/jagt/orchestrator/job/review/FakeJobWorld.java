package dev.jagt.orchestrator.job.review;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;

import dev.jagt.orchestrator.job.verdict.MasterRuling;
import dev.jagt.orchestrator.service.CommandService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.review.ReviewSweepService;
import dev.jagt.orchestrator.service.review.ReviewSweepService.SweepResult;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * Three tasks over one state file, the jobs that tell about them, and a clock; a restart rebuilds
 * every service over the same file.
 */
public final class FakeJobWorld implements AutoCloseable {

  private final Path root;
  private final FakeJobTimeline timeline;
  private final FakeJobSteps steps;
  private final FakeJobTelling told;

  public FakeJobWorld(
      FakeJobStart start,
      FakeSweepKind sweep,
      ReviewSweepService sweeps,
      MasterRuling ruling,
      CommandService commands) {
    sweep.answers(SweepResult.Kind.PENDING);
    FakeJobFakes fakes = new FakeJobFakes();
    FakeJobStage stage = FakeJobStage.staged(start);
    root = stage.root();
    FakeJobWiring wiring = new FakeJobWiring(stage, fakes, sweeps, ruling, commands);
    StateService state = stateService().withRoot(root).build();
    stage.seed(state, fakes.getClock(), start);
    timeline = new FakeJobTimeline(wiring.rebuilt(state));
    steps = new FakeJobSteps(timeline, wiring, stage, fakes.getClock(), sweep);
    told = new FakeJobTelling(fakes);
  }

  public void run(List<FakeJobStep> script) {
    script.forEach(this::run);
  }

  public void run(FakeJobStep step) {
    steps.run(step);
    told.recorded(timeline.getVersion(), timeline.getStarts());
  }

  public List<FakeJobTold> sent() {
    return told.sent();
  }

  public List<FakeJobSaid> said() {
    return told.said();
  }

  @Override
  public void close() {
    try (Stream<Path> files = Files.walk(root)) {
      files.sorted(Comparator.reverseOrder()).forEach(file -> file.toFile().delete());
    } catch (IOException e) {
      throw new UncheckedIOException("cannot walk " + root, e);
    }
  }
}
