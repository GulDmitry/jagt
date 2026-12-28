package dev.jagt.orchestrator.job.custom;

import dev.jagt.orchestrator.config.outside.CustomJobConfig;
import dev.jagt.orchestrator.config.outside.JobsConfig;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.job.JobSource;
import dev.jagt.orchestrator.job.ScheduledJob;
import dev.jagt.orchestrator.service.ConfigService;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.support.CronExpression;
import org.springframework.stereotype.Component;

/**
 * The jobs {@code jobs.custom} lists. An entry the start check refuses is left out here, so the
 * check names it before the scheduler can fail on it.
 */
@Component
@RequiredArgsConstructor
public class CustomJobs implements JobSource {

  private final ConfigService config;
  private final OrchestratorPaths paths;
  private final CustomJobRuns runs;

  @Override
  public List<ScheduledJob> jobs() {
    JobsConfig written = config.load().outside().jobs();
    if (written == null) {
      return List.of();
    }
    Set<String> seen = new HashSet<>();
    return written.customOrNone().stream()
        .filter(job -> !job.idOrBlank().isEmpty() && seen.add(job.idOrBlank()))
        .filter(job -> CronExpression.isValidExpression(job.cronOrBlank()))
        .<ScheduledJob>map(job -> job(job, paths.configFile()))
        .toList();
  }

  private ScheduledJob job(CustomJobConfig job, Path configFile) {
    return new CustomJob(
        job,
        CronExpression.parse(job.cronOrBlank()),
        configFile.resolveSibling(job.promptOrBlank()),
        runs);
  }
}
