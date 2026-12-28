package dev.jagt.orchestrator.service.launch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.session.SessionsConfig;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeHost;
import java.time.Duration;
import java.util.Optional;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@Tag("scenario:server-environment/a-start-waits-for-memory")
class StartGateTest {

  private static final long MEGABYTE = 1024L * 1024L;

  private final FakeClock clock = new FakeClock();
  private final ConfigService config = mock(ConfigService.class);
  private final TaskState task = TaskStateBuilder.of("shop", "/wt", TaskStatus.NEW).build();

  @ParameterizedTest
  @CsvSource({
    "4096,3000,2048,true",
    "4096,2049,2048,true",
    "2048,0,4096,true",
    "4096,2048,2048,false",
    "4096,0,2048,false"
  })
  void aStartWaitsOnlyWhenTheLimitLessTheUseLeavesLessThanOneSession(
      long limitMegabytes, long usedMegabytes, int sessionMegabytes, boolean waits) {
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withSessions(
                    new SessionsConfig(null, null, null, null, null, null, sessionMegabytes)));
    FakeHost host =
        FakeHost.machine().withMemory(limitMegabytes * MEGABYTE, usedMegabytes * MEGABYTE);

    assertThat(new StartGate(_ -> null, config, host, clock).shortage().isPresent())
        .isEqualTo(waits);
  }

  @Test
  void aStartNeverWaitsWhereTheMachineSetsNoLimit() {
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withSessions(new SessionsConfig(null, null, null, null, null, null, 2048)));

    assertThat(new StartGate(_ -> null, config, FakeHost.machine(), clock).shortage()).isEmpty();
  }

  @Test
  void aStartNeverWaitsWhereNoSessionSizeIsConfigured() {
    when(config.load()).thenReturn(ConfigFile.defaults());
    FakeHost host = FakeHost.machine().withMemory(1, 1);

    assertThat(new StartGate(_ -> null, config, host, clock).shortage()).isEmpty();
  }

  @Test
  void holdsTheStartNamingTheShortageWhileTheMemoryHasNoRoom() {
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withSessions(new SessionsConfig(null, null, null, null, null, null, 2500)));
    FakeHost host = FakeHost.machine().withMemory(2000 * MEGABYTE, 0);

    Optional<String> blocked =
        new StartGate(_ -> null, config, host, clock).blocked(Optional.of(task));

    assertThat(blocked).hasValueSatisfying(reason -> assertThat(reason).contains("2500 MB"));
  }

  @Test
  void holdsTheStartNamingTheCredentialBeforeAskingTheMemory() {
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withSessions(new SessionsConfig(null, null, null, null, null, null, 2500)));
    FakeHost host = FakeHost.machine().withMemory(2000 * MEGABYTE, 0);

    Optional<String> blocked =
        new StartGate(_ -> "credential check 'npm registry' fails", config, host, clock)
            .blocked(Optional.of(task));

    assertThat(blocked).contains("credential check 'npm registry' fails");
  }

  @ParameterizedTest
  @CsvSource({"3000,0,true", "4096,0,false", "3000,2,false"})
  void theSecondStartOfOneTickWaitsOnlyWhereNoSecondSessionFitsAndTheFirstHasNotSettled(
      long limitMegabytes, long settledMinutes, boolean waits) {
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withSessions(new SessionsConfig(null, null, null, null, null, null, 2048)));
    FakeHost host = FakeHost.machine().withMemory(limitMegabytes * MEGABYTE, 0);
    StartGate gate = new StartGate(_ -> null, config, host, clock);
    gate.blocked(Optional.of(task));

    clock.advance(Duration.ofMinutes(settledMinutes));

    assertThat(gate.blocked(Optional.of(task)).isPresent()).isEqualTo(waits);
  }

  @Test
  void countsNoStartAgainstTheNextWhereTheCredentialRefusedIt() {
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withSessions(new SessionsConfig(null, null, null, null, null, null, 2048)));
    FakeHost host = FakeHost.machine().withMemory(3000 * MEGABYTE, 0);
    StartGate refusing = new StartGate(_ -> "credential check fails", config, host, clock);
    refusing.blocked(Optional.of(task));

    assertThat(refusing.shortage()).isEmpty();
  }

  @Test
  void letsTheStartGoWhenTheCredentialHoldsAndTheMemoryHasRoom() {
    when(config.load()).thenReturn(ConfigFile.defaults());

    Optional<String> blocked =
        new StartGate(_ -> null, config, FakeHost.machine(), clock).blocked(Optional.of(task));

    assertThat(blocked).isEmpty();
  }
}
