package dev.jagt.orchestrator.job.custom;

import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.service.CustomJobConfig;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.scheduling.support.CronExpression;

/** One entry of {@code jobs.custom}: a cron, and one headless call per tick. */
public record CustomJob(
    CustomJobConfig config, CronExpression schedule, Path prompt, CustomJobRuns runs)
    implements BackgroundJob {

  @Override
  public String id() {
    return config.idOrBlank();
  }

  @Override
  public String describe() {
    return "your own job: " + config.cronOrBlank() + " UTC";
  }

  @Override
  public @Nullable Duration every() {
    return null;
  }

  @Override
  public Optional<CronExpression> cron() {
    return Optional.of(schedule);
  }

  @Override
  public JobOutcome run() {
    runs.run(id(), prompt, config.toolsOrNone());
    return JobOutcome.ran();
  }
}
