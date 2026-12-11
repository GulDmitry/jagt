package dev.jagt.orchestrator.startup;

import static dev.jagt.orchestrator.startup.TestStartupConfigBuilder.startupConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.config.source.SpringReadKeys;
import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.port.terminal.TaskWindows;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ConfigCheckNumbersTest {

  @TempDir private Path root;
  private final TaskWindows sessions = mock(TaskWindows.class);
  private ConfigCheck check;

  @BeforeEach
  void checkOverTheTempRoot() {
    TestStartupConfigBuilder config = startupConfig().withRoot(root);
    check =
        new ConfigCheck(
            config.build(mock(AgentTranscript.class)),
            config.paths(),
            sessions,
            new WorkingDirHost(root),
            new SpringReadKeys());
  }

  @ParameterizedTest
  @ValueSource(ints = {-1, 0, 20, 999})
  void refusesRoundsOutsideOneToNineteenNamingKeyValueAndRange(int rounds) throws Exception {
    Files.writeString(
        root.resolve("jagt.yml"),
        "orchestrator:\n  loopBreaker: { rounds: %d }\n".formatted(rounds));

    assertThat(check.problems())
        .containsExactly(
            new Problem(
                "orchestrator.loopBreaker.rounds",
                "orchestrator.loopBreaker.rounds is " + rounds + ": it must be 1 to 19."));
  }

  @Test
  void refusesKeyWithNoCeilingBelowOneSayingAtLeastOne() throws Exception {
    Files.writeString(root.resolve("jagt.yml"), "orchestrator:\n  maxTasks: 0\n");

    assertThat(check.problems())
        .containsExactly(
            new Problem(
                "orchestrator.maxTasks", "orchestrator.maxTasks is 0: it must be at least 1."));
  }

  @ParameterizedTest
  @ValueSource(ints = {1, 19})
  void acceptsRoundsAtEitherEndOfTheirRange(int rounds) throws Exception {
    Files.writeString(
        root.resolve("jagt.yml"),
        "orchestrator:\n  loopBreaker: { rounds: %d }\n".formatted(rounds));

    assertThat(check.problems()).isEmpty();
  }

  @Test
  void refusesWaitingMaxIntervalBelowTheMaxIntervalSayingAtLeastTheMax() throws Exception {
    Files.writeString(
        root.resolve("jagt.yml"),
        "orchestrator:\n  autoReview: { maxIntervalMinutes: 90, waitingMaxIntervalMinutes: 80 }\n");

    assertThat(check.problems())
        .containsExactly(
            new Problem(
                "orchestrator.autoReview.waitingMaxIntervalMinutes",
                "orchestrator.autoReview.waitingMaxIntervalMinutes is 80: it must be at least"
                    + " 90."));
  }

  @Test
  void startsOnTheDefaultsWhereNoNumberIsSet() throws Exception {
    Files.writeString(root.resolve("jagt.yml"), "orchestrator: {}\n");

    assertThat(check.problems()).isEmpty();
  }
}
