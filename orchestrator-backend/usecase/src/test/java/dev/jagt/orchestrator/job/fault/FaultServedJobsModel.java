package dev.jagt.orchestrator.job.fault;

import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.stop.TaskStops;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import java.util.stream.Stream;

/** The jobs no schedule ticks yet, built as production builds them. */
final class FaultServedJobsModel {

  private final FaultVerdictJobsModel verdict = new FaultVerdictJobsModel();
  private final FaultReviewJobsModel review = new FaultReviewJobsModel();
  private final FaultSessionJobsModel session = new FaultSessionJobsModel();
  private final FaultHousekeepingJobsModel housekeeping = new FaultHousekeepingJobsModel();
  private final FaultOperatorJobsModel operator = new FaultOperatorJobsModel();
  private final FaultHostJobsModel host = new FaultHostJobsModel();

  List<BackgroundJob> build(
      Path root,
      StateService state,
      ConfigService config,
      TaskStops stops,
      Clock clock,
      Reach reach) {
    return Stream.of(
            verdict.build(state, config),
            review.build(config),
            session.build(root, clock),
            housekeeping.build(config, reach),
            operator.build(root, state, config, stops, clock),
            host.build(config, reach))
        .flatMap(List::stream)
        .toList();
  }

  void close() {
    verdict.close();
    review.close();
    session.close();
    housekeeping.close();
    operator.close();
    host.close();
  }
}
