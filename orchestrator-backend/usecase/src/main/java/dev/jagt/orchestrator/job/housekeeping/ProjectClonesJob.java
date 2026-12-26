package dev.jagt.orchestrator.job.housekeeping;

import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.port.JobFaults;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationStartedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Clones every project named by url whose folder is missing: at start before the checks run, and
 * again each minute for a clone that failed.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ProjectClonesJob implements BackgroundJob {

  private static final String DRIVER = "clone";

  private final ConfigService configService;
  private final ProjectCloner cloner;
  private final Reach reach;
  private final JobFaults faults;

  private volatile boolean cloning;

  @Override
  public String id() {
    return "project-clones";
  }

  @Override
  public String describe() {
    return "clones a project named by url whose folder under the data folder is missing";
  }

  @Override
  public Duration every() {
    return Duration.ofMinutes(1);
  }

  @EventListener(ApplicationStartedEvent.class)
  @Order(Ordered.HIGHEST_PRECEDENCE)
  public void cloneAtStart() {
    faults.isolated("project clones", "the next run asks again", this::run);
  }

  public boolean cloning() {
    return cloning;
  }

  @Override
  public synchronized JobOutcome run() {
    Map<String, ProjectConfig> missing = new LinkedHashMap<>(configService.load().projects());
    missing
        .values()
        .removeIf(project -> !project.hasUrl() || Files.exists(Path.of(project.path())));
    if (missing.isEmpty()) {
      return JobOutcome.skipped("no project folder is missing");
    }
    cloning = true;
    try {
      List<String> failed = new ArrayList<>();
      missing.forEach((key, project) ->
          clone(key, String.valueOf(project.url()), Path.of(project.path()))
              .ifPresent(failed::add));
      return failed.isEmpty() ? JobOutcome.ran() : JobOutcome.faulted(failed.getFirst());
    } finally {
      cloning = false;
    }
  }

  private Optional<String> clone(String key, String url, Path folder) {
    String cause = cloner.clone(url, folder);
    if (cause == null) {
      reach.reached(DRIVER, key);
      log.atInfo().setMessage("project cloned").addKeyValue("project", key).log();
      return Optional.empty();
    }
    reach.lost(new ReachLost(DRIVER, key, List.of(), cause), () -> !Files.exists(folder));
    return Optional.of(cause);
  }
}
