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
public final class JobWorldModel implements AutoCloseable {

  private final Path root;
  private final JobTimelineModel timeline;
  private final JobStepsModel steps;
  private final JobTellingModel told;

  public JobWorldModel(
      JobStartModel start,
      JobSweepKindModel sweep,
      ReviewSweepService sweeps,
      MasterRuling ruling,
      CommandService commands) {
    sweep.answers(SweepResult.Kind.PENDING);
    JobFakesModel fakes = new JobFakesModel();
    JobStageModel stage = JobStageModel.staged(start);
    root = stage.root();
    JobWiringModel wiring = new JobWiringModel(stage, fakes, sweeps, ruling, commands);
    StateService state = stateService().withRoot(root).build();
    stage.seed(state, fakes.getClock(), start);
    timeline = new JobTimelineModel(wiring.rebuilt(state));
    steps = new JobStepsModel(timeline, wiring, stage, fakes.getClock(), sweep);
    told = new JobTellingModel(fakes);
  }

  public void run(List<JobStepModel> script) {
    script.forEach(this::run);
  }

  public void run(JobStepModel step) {
    steps.run(step);
    told.recorded(timeline.getVersion(), timeline.getStarts());
  }

  public List<JobToldModel> sent() {
    return told.sent();
  }

  public List<JobSaidModel> said() {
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
