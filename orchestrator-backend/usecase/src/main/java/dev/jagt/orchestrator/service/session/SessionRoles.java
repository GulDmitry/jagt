package dev.jagt.orchestrator.service.session;

import dev.jagt.orchestrator.port.agent.CliDriver;
import dev.jagt.orchestrator.port.agent.SubscriptionUsage;
import dev.jagt.orchestrator.task.TaskState;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** The roles of the CLI a task's session runs in, whichever one {@code agent.cli} names. */
@Component
public record SessionRoles(AgentRoles running, CliDrivers drivers) {

  private AgentRoles rolesOf(CliDriver driver) {
    return new AgentRoles(
        driver.launch(),
        driver.provisioning(),
        driver.files(),
        driver.screen(),
        driver.transcript());
  }

  /** The reader of the usage limit of the CLI the session runs in; empty where it ran in none. */
  public Optional<SubscriptionUsage> usageOf(TaskState task) {
    return Optional.ofNullable(task.work().session().cli())
        .flatMap(drivers::of)
        .flatMap(CliDriver::usage);
  }

  public AgentRoles of(TaskState task) {
    String cli = task.work().session().cli();
    return cli == null ? running : drivers.of(cli).map(this::rolesOf).orElse(running);
  }
}
