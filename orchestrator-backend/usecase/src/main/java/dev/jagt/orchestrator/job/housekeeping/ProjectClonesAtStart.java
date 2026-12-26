package dev.jagt.orchestrator.job.housekeeping;

import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.service.Causes;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationStartedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** Runs the project clones once before the checks, with no run of a schedule to book against. */
@Component
@RequiredArgsConstructor
@Slf4j
public class ProjectClonesAtStart {

  private final ProjectClonesJob clones;

  @EventListener(ApplicationStartedEvent.class)
  @Order(Ordered.HIGHEST_PRECEDENCE)
  public void cloneAtStart() {
    try {
      clones.run();
    } catch (PortFailure failed) {
      log.atWarn()
          .setMessage("project clones at start failed")
          .setCause(failed)
          .addKeyValue("cause", Causes.of(failed))
          .addKeyValue("effect", "the next run asks again")
          .log();
    }
  }
}
