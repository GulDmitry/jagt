package dev.jagt.orchestrator.service.deploy;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.config.InfraWaitProperties;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskProject;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.InfraRetry;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class InfraRetriesTest {

  @TempDir private Path dir;

  private StateService state;
  private InfraRetries retries;

  private static final Instant NOW = Instant.parse("2026-10-29T10:00:00Z");
  private static final InfraRetry SENT_FIRST =
      new InfraRetry(
          1_000,
          "shop",
          "https://host.invalid/p/1",
          "unit-tests",
          "runner_system_failure",
          true,
          1,
          3);
  private static final InfraRetry SENT_SECOND =
      new InfraRetry(
          2_000,
          "shop",
          "https://host.invalid/p/1",
          "unit-tests",
          "runner_system_failure",
          true,
          1,
          3);

  @BeforeEach
  void startsWithAnEmptyState() {
    state = stateService().withRoot(dir).build();
    retries =
        new InfraRetries(state, InfraWaitProperties.defaults(), Clock.fixed(NOW, ZoneOffset.UTC));
  }

  @Nested
  class RetryArming {
    @Test
    void armsTheFirstRetryFiveMinutesOut() {
      state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING).build());

      Optional<InfraRetry> armed =
          retries.arm(
              new TaskProject("ABC-42", "shop"),
              "https://host.invalid/p/1",
              "unit-tests",
              "runner_system_failure");

      assertThat(armed.orElseThrow().at()).isEqualTo(NOW.plusSeconds(300).toEpochMilli());
      assertThat(state.task("ABC-42").orElseThrow().checks().infraRetries())
          .containsExactly(armed.get());
    }

    @Test
    void numbersTheFirstRetryOneOfTwo() {
      state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING).build());

      Optional<InfraRetry> armed =
          retries.arm(
              new TaskProject("ABC-42", "shop"),
              "https://host.invalid/p/1",
              "unit-tests",
              "runner_system_failure");

      assertThat(armed.orElseThrow().attempt()).isEqualTo(1);
      assertThat(armed.orElseThrow().of()).isEqualTo(2);
    }

    @Test
    void keepsTheTimeOfRetryAlreadyArmedForTheSamePipeline() {
      state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING).build());
      InfraRetry first =
          retries
              .arm(
                  new TaskProject("ABC-42", "shop"),
                  "https://host.invalid/p/1",
                  "unit-tests",
                  "runner_system_failure")
              .orElseThrow();

      Optional<InfraRetry> again =
          retries.arm(
              new TaskProject("ABC-42", "shop"),
              "https://host.invalid/p/1",
              "unit-tests",
              "runner_system_failure");

      assertThat(again).contains(first);
    }

    @Test
    void armsTheSecondRetryFifteenMinutesOutAfterTheFirstWasSent() {
      state.putTask(
          "ABC-42",
          TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
              .build()
              .withChecks(c -> c.withInfraRetries(List.of(SENT_FIRST))));

      Optional<InfraRetry> armed =
          retries.arm(
              new TaskProject("ABC-42", "shop"),
              "https://host.invalid/p/1",
              "unit-tests",
              "runner_system_failure");

      assertThat(armed.orElseThrow().at()).isEqualTo(NOW.plusSeconds(15 * 60).toEpochMilli());
      assertThat(armed.orElseThrow().attempt()).isEqualTo(2);
    }

    @Test
    void armsTheThirdRetryDueAtOnceAfterTwoWereSent() {
      state.putTask(
          "ABC-42",
          TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
              .build()
              .withChecks(c -> c.withInfraRetries(List.of(SENT_FIRST, SENT_SECOND))));

      Optional<InfraRetry> armed =
          retries.arm(
              new TaskProject("ABC-42", "shop"),
              "https://host.invalid/p/1",
              "unit-tests",
              "runner_system_failure");

      assertThat(armed.orElseThrow().at()).isEqualTo(NOW.toEpochMilli());
    }

    @Test
    void armsNothingWhereNoWaitIsConfigured() {
      state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING).build());
      InfraRetries none =
          new InfraRetries(
              state, new InfraWaitProperties(List.of()), Clock.fixed(NOW, ZoneOffset.UTC));

      Optional<InfraRetry> armed =
          none.arm(
              new TaskProject("ABC-42", "shop"),
              "https://host.invalid/p/1",
              "unit-tests",
              "runner_system_failure");

      assertThat(armed).isEmpty();
    }

    @Test
    void waitsTheLastConfiguredWaitWhereFewerWaitsThanRerunsAreConfigured() {
      state.putTask(
          "ABC-42",
          TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
              .build()
              .withChecks(c -> c.withInfraRetries(List.of(SENT_FIRST))));
      InfraRetries single =
          new InfraRetries(
              state,
              new InfraWaitProperties(List.of(Duration.ofMinutes(7))),
              Clock.fixed(NOW, ZoneOffset.UTC));

      Optional<InfraRetry> armed =
          single.arm(
              new TaskProject("ABC-42", "shop"),
              "https://host.invalid/p/1",
              "unit-tests",
              "runner_system_failure");

      assertThat(armed.orElseThrow().at()).isEqualTo(NOW.plusSeconds(7 * 60).toEpochMilli());
    }
  }

  @Nested
  class RetryListing {
    @Test
    void namesTheRetryArmedOnTheTaskAndNoneOnAnother() {
      InfraRetry waiting =
          InfraRetry.armed(
              NOW.plusSeconds(1).toEpochMilli(),
              "shop",
              "https://host.invalid/p/1",
              "a",
              "api_failure",
              1,
              2);
      state.putTask(
          "ABC-42",
          TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
              .build()
              .withChecks(c -> c.withInfraRetries(List.of(waiting))));
      state.putTask("ABC-43", TaskStateBuilder.of("proj", "/wt2", TaskStatus.CI_POLLING).build());

      assertThat(retries.armed("ABC-42")).contains(waiting);
      assertThat(retries.armed("ABC-43")).isEmpty();
    }

    @Test
    void readsTheRetriesSentAsTheStopsEvidence() {
      state.putTask(
          "ABC-42",
          TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
              .build()
              .withChecks(c -> c.withInfraRetries(List.of(SENT_FIRST, SENT_SECOND))));

      assertThat(retries.spent("ABC-42")).contains("unit-tests: runner_system_failure, 2 reruns");
    }

    @Test
    void countsOnlyTheRetriesSentNotTheOneStillArmed() {
      InfraRetry armed =
          InfraRetry.armed(9_000, "shop", "https://host.invalid/p/1", "lint", "api_failure", 2, 2);
      state.putTask(
          "ABC-42",
          TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
              .build()
              .withChecks(c -> c.withInfraRetries(List.of(SENT_FIRST, armed))));

      assertThat(retries.spent("ABC-42")).contains("unit-tests: runner_system_failure, 1 reruns");
    }

    @Test
    void namesNoSpentRetriesWhereOnlyOneIsArmed() {
      InfraRetry armed =
          InfraRetry.armed(9_000, "shop", "https://host.invalid/p/1", "lint", "api_failure", 1, 2);
      state.putTask(
          "ABC-42",
          TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
              .build()
              .withChecks(c -> c.withInfraRetries(List.of(armed))));

      assertThat(retries.spent("ABC-42")).isEmpty();
    }

    @Test
    void recordsSentRetryAsMoveWithoutChangingTheStatus() {
      InfraRetry armed =
          InfraRetry.armed(
              1_000,
              "shop",
              "https://host.invalid/p/1",
              "unit-tests",
              "runner_system_failure",
              1,
              3);
      state.putTask(
          "ABC-42",
          TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
              .build()
              .withChecks(c -> c.withInfraRetries(List.of(armed))));

      retries.sent("ABC-42", armed);

      TaskState after = state.task("ABC-42").orElseThrow();
      assertThat(after.checks().infraRetries()).containsExactly(armed.sentAt(NOW.toEpochMilli()));
      assertThat(after.standing().history()).hasSize(2);
      assertThat(after.standing().status()).isEqualTo(TaskStatus.CI_POLLING);
    }

    @Test
    void forgetsOnlyTheArmedRetryWhenTheSentOnesAreKept() {
      InfraRetry sent =
          new InfraRetry(
              1_000,
              "shop",
              "https://host.invalid/p/1",
              "unit-tests",
              "runner_system_failure",
              true,
              1,
              3);
      List<InfraRetry> held =
          List.of(
              sent,
              InfraRetry.armed(
                  9_000,
                  "shop",
                  "https://host.invalid/p/1",
                  "unit-tests",
                  "runner_system_failure",
                  1,
                  3));
      state.putTask(
          "ABC-42",
          TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
              .build()
              .withChecks(c -> c.withInfraRetries(held)));

      retries.clearArmed("ABC-42");

      assertThat(state.task("ABC-42").orElseThrow().checks().infraRetries()).containsExactly(sent);
    }
  }
}
