package dev.jagt.orchestrator.service.session;

import static dev.jagt.orchestrator.testing.TestCliDriverBuilder.cliDriver;
import static dev.jagt.orchestrator.testing.TestSessionRolesBuilder.sessionRoles;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.agent.SubscriptionUsage;
import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Reading;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SessionRolesTest {

  private final AgentTranscript claudeTranscript = _ -> new Reading.Read<>(1L);
  private final AgentTranscript codexTranscript = _ -> new Reading.Read<>(2L);
  private final SessionRoles roles =
      sessionRoles()
          .withTranscript(claudeTranscript)
          .withDrivers(List.of(cliDriver("codex").withTranscript(codexTranscript).build()))
          .build();

  @Test
  void readsSessionThroughTheCliItsRungNames() {
    TaskState onCodex =
        TaskStateBuilder.of("shop", "/wt", TaskStatus.IN_PROGRESS)
            .build()
            .withWork(w -> w.withCli("codex"));

    assertThat(roles.of(onCodex).transcript()).isSameAs(codexTranscript);
  }

  @Test
  void readsSessionThroughTheRunningCliWhenItRecordedNone() {
    TaskState plain = TaskStateBuilder.of("shop", "/wt", TaskStatus.IN_PROGRESS).build();

    assertThat(roles.of(plain).transcript()).isSameAs(claudeTranscript);
  }

  @Test
  void readsSessionThroughTheRunningCliWhenItsCliHasNoDriver() {
    TaskState gone =
        TaskStateBuilder.of("shop", "/wt", TaskStatus.IN_PROGRESS)
            .build()
            .withWork(w -> w.withCli("vanished"));

    assertThat(roles.of(gone).transcript()).isSameAs(claudeTranscript);
  }

  @Test
  void readsTheUsageLimitOfTheCliItsRungNames() {
    SubscriptionUsage codexUsage = () -> new SubscriptionUsage.NoSubscription();
    SessionRoles withUsage =
        sessionRoles()
            .withDrivers(List.of(cliDriver("codex").withUsage(Optional.of(codexUsage)).build()))
            .build();
    TaskState onCodex =
        TaskStateBuilder.of("shop", "/wt", TaskStatus.IN_PROGRESS)
            .build()
            .withWork(w -> w.withCli("codex"));

    assertThat(withUsage.usageOf(onCodex)).containsSame(codexUsage);
  }

  @Test
  void readsNoUsageLimitForSessionThatRecordedNoCli() {
    TaskState plain = TaskStateBuilder.of("shop", "/wt", TaskStatus.IN_PROGRESS).build();

    assertThat(roles.usageOf(plain)).isEmpty();
  }
}
