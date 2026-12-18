package dev.jagt.orchestrator.adapter.agent;

import static dev.jagt.orchestrator.testing.TestCliDriverBuilder.cliDriver;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.port.agent.CliDriver;
import dev.jagt.orchestrator.port.agent.SessionLog;
import dev.jagt.orchestrator.port.agent.SubscriptionUsage;
import dev.jagt.orchestrator.port.agent.role.AgentLaunch;
import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class RunningRolesConfigurationTest {

  private final CliDriver driver = cliDriver("codex").build();
  private final ApplicationContextRunner runner =
      new ApplicationContextRunner()
          .withConfiguration(AutoConfigurations.of(RunningRolesConfiguration.class));

  @Test
  void theRunningCliRolesAreTheObjectsItsDriverBuilt() {
    runner
        .withBean(RunningDriver.class, () -> new RunningDriver(driver))
        .run(context -> {
          assertThat(context.getBean(AgentLaunch.class)).isSameAs(driver.launch());
          assertThat(context.getBean(AgentTranscript.class)).isSameAs(driver.transcript());
          assertThat(context.getBean(SessionLog.class)).isSameAs(driver.log());
        });
  }

  @Test
  void theRunningAgentRuntimeIsTheIdentityItsDriverBuilt() {
    runner
        .withBean(RunningDriver.class, () -> new RunningDriver(driver))
        .run(
            context -> assertThat(context.getBean(AgentRuntime.class)).isSameAs(driver.identity()));
  }

  @Test
  void theRunningSubscriptionReaderIsTheOneItsDriverBuilt() {
    SubscriptionUsage reader = () -> new SubscriptionUsage.NoSubscription();
    CliDriver reading = cliDriver("codex").withUsage(Optional.of(reader)).build();

    runner
        .withBean(RunningDriver.class, () -> new RunningDriver(reading))
        .run(context -> assertThat(context.getBean(SubscriptionUsage.class)).isSameAs(reader));
  }

  @Test
  void noSubscriptionReaderIsWiredWhereTheRunningDriverHasNone() {
    runner
        .withBean(RunningDriver.class, () -> new RunningDriver(driver))
        .run(context ->
            assertThat(context.getBeanProvider(SubscriptionUsage.class).getIfAvailable()).isNull());
  }

  @Test
  void noRoleIsWiredWhereTheRunningCliHasNoDriver() {
    runner.run(context -> assertThat(context).doesNotHaveBean(AgentLaunch.class));
  }
}
