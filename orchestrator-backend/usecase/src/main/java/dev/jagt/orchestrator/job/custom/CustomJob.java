package dev.jagt.orchestrator.job.custom;

import dev.jagt.orchestrator.config.outside.CustomJobConfig;
import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.job.JobOutcome;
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
    return runs.run(id(), prompt, config.toolsOrNone());
  }
}
