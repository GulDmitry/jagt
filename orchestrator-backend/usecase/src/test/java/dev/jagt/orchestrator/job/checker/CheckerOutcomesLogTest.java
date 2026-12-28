package dev.jagt.orchestrator.job.checker;

import static dev.jagt.orchestrator.job.TestAskedDeployBuilder.askedDeploy;
import static dev.jagt.orchestrator.job.checker.TestCheckerOutcomesBuilder.checkerOutcomes;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import ch.qos.logback.classic.spi.ILoggingEvent;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.acceptance.AcceptanceDecline;
import dev.jagt.orchestrator.task.acceptance.AcceptanceVerdict;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class CheckerOutcomesLogTest {

  private static final String TIP = "proj@0123456789abcdef";
  private static final String OTHER = "proj@fedcba9876543210";
  private static final String DEV = "https://dev.example.test";

  @TempDir private Path root;

  private CheckerOutcomes outcomes;
  private TaskState task;

  @BeforeEach
  void deployedTask() {
    StateService state = stateService().withRoot(root).build();
    task = askedDeploy().build();
    state.putTask("ABC-42", task);
    outcomes = checkerOutcomes().build(mock(StepRelay.class), root, state);
  }

  static Stream<Arguments> endings() {
    AcceptanceVerdict.Flows dev = new AcceptanceVerdict.Flows(List.of(), DEV);
    AcceptanceVerdict.Flows none = AcceptanceVerdict.Flows.none();
    AcceptanceVerdict.Row met =
        new AcceptanceVerdict.Row("login works", AcceptanceVerdict.Status.MET, "200");
    AcceptanceVerdict.Row notMet =
        new AcceptanceVerdict.Row("login works", AcceptanceVerdict.Status.NOT_MET, "500");
    AcceptanceVerdict.Row unprovable =
        new AcceptanceVerdict.Row("login works", AcceptanceVerdict.Status.UNPROVABLE, "no user");
    return Stream.of(
        Arguments.of(
            new AcceptanceVerdict(TIP, "", List.of(met), "", "", dev),
            List.of("task=ABC-42", "sha=" + TIP, "url=" + DEV, "verdict=passed"),
            "question"),
        Arguments.of(
            new AcceptanceVerdict(TIP, "", List.of(notMet), "", "", dev),
            List.of("verdict=not met", "url=" + DEV),
            "question"),
        Arguments.of(
            new AcceptanceVerdict(TIP, "no browser", List.of(), "", "", dev),
            List.of("verdict=failed", "url=" + DEV),
            "question"),
        Arguments.of(
            new AcceptanceVerdict(TIP, "", List.of(), "", DEV, dev),
            List.of("verdict=waiting", "url=" + DEV),
            "question"),
        Arguments.of(
            new AcceptanceVerdict(OTHER, "", List.of(met), "", "", dev),
            List.of("verdict=dropped", "sha=" + OTHER),
            "question"),
        Arguments.of(
            new AcceptanceVerdict(TIP, "", List.of(met), "", "", none),
            List.of("verdict=passed", "url=unknown"),
            "question"),
        Arguments.of(
            new AcceptanceVerdict(TIP, "", List.of(unprovable), "which user?", "", dev),
            List.of("verdict=asks", "question=which user?"),
            "no-such-key"));
  }

  @Tag("scenario:acceptance/an-ending-logs-one-line")
  @Tag("scenario:acceptance/an-asks-ending-logs-its-question")
  @ParameterizedTest
  @MethodSource("endings")
  void logsOneLineNamingWhatWasCheckedAndHowItEnded(
      AcceptanceVerdict verdict, List<String> said, String absentKey) {
    try (FakeLogCapture log = new FakeLogCapture(AcceptanceEnded.class)) {
      outcomes.apply("ABC-42", task, verdict);

      assertThat(log.events())
          .filteredOn(event -> "acceptance ended".equals(event.getMessage()))
          .singleElement()
          .extracting(ILoggingEvent::getKeyValuePairs)
          .satisfies(pairs -> {
            assertThat(pairs).extracting(pair -> pair.key + "=" + pair.value).containsAll(said);
            assertThat(pairs).extracting(pair -> pair.key).doesNotContain(absentKey);
          });
    }
  }

  @Test
  void logsTheDisputeAsTheQuestionWhenAcceptanceDisputesTheDecline() {
    AcceptanceDecline decline = new AcceptanceDecline(TIP, "", "the page still 500s");
    try (FakeLogCapture log = new FakeLogCapture(AcceptanceEnded.class)) {
      outcomes.declined("ABC-42", decline, false, false);

      assertThat(log.events())
          .singleElement()
          .extracting(ILoggingEvent::getKeyValuePairs)
          .satisfies(pairs ->
              assertThat(pairs)
                  .extracting(pair -> pair.key + "=" + pair.value)
                  .contains(
                      "task=ABC-42",
                      "sha=" + TIP,
                      "verdict=disputes",
                      "question=the page still 500s"));
    }
  }

  @Tag("scenario:acceptance/an-ending-logs-one-line")
  @Test
  void logsTheDisputeAsTheQuestionWhenAcceptanceDisputesAgain() {
    AcceptanceDecline decline = new AcceptanceDecline(TIP, "", "the page still 500s");
    try (FakeLogCapture log = new FakeLogCapture(AcceptanceEnded.class)) {
      outcomes.declined("ABC-42", decline, true, true);

      assertThat(log.events())
          .singleElement()
          .extracting(ILoggingEvent::getKeyValuePairs)
          .satisfies(pairs ->
              assertThat(pairs)
                  .extracting(pair -> pair.key + "=" + pair.value)
                  .contains("verdict=disputes again", "question=the page still 500s"));
    }
  }
}
