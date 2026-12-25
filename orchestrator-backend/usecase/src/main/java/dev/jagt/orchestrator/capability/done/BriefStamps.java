package dev.jagt.orchestrator.capability.done;

import dev.jagt.orchestrator.config.role.brief.RoleBriefs;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.task.FinishedTask;
import dev.jagt.orchestrator.task.FinishedTask.Stamp;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Puts the versions in force on a finished task's record. */
@Component
@RequiredArgsConstructor
public class BriefStamps {

  private final RoleBriefs briefs;
  private final ConfigService config;

  public FinishedTask stamp(FinishedTask record) {
    String model = config.load().arbiter().modelOrInherited();
    return record.withStamp(new Stamp(briefs.digests(), model.isEmpty() ? null : model));
  }
}
