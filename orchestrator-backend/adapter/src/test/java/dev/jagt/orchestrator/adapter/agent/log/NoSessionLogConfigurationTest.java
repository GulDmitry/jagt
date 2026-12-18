package dev.jagt.orchestrator.adapter.agent.log;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.agent.SessionLog;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class NoSessionLogConfigurationTest {

  private final ApplicationContextRunner runner =
      new ApplicationContextRunner().withUserConfiguration(NoSessionLogConfiguration.class);

  @Test
  void noSessionLogIsWiredWhenNoDriverWiredOne() {
    runner.run(
        context -> assertThat(context.getBean(SessionLog.class)).isInstanceOf(NoSessionLog.class));
  }

  @Test
  void theLogOfTheRunningDriverIsKept() {
    SessionLog driversOwn = (_, from, _) -> SessionLog.Spent.nothing(from);

    runner
        .withBean(SessionLog.class, () -> driversOwn)
        .run(context -> assertThat(context.getBean(SessionLog.class)).isSameAs(driversOwn));
  }
}
