package dev.jagt.orchestrator.adapter.assistant;

import static dev.jagt.orchestrator.adapter.assistant.TestHeadlessClaudeBuilder.headlessClaude;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import dev.jagt.orchestrator.adapter.FakeProcesses;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.protocol.TicketRead;
import dev.jagt.orchestrator.protocol.read.ReviewRead;
import dev.jagt.orchestrator.service.usage.UsageTracker;
import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.json.JsonMapper;

class HeadlessRepliesTest {

  private final FakeProcesses runner =
      new FakeProcesses()
          .answering(new Processes.Result(0, "{\"structured_output\":{\"exists\":false}}", ""));
  private final HeadlessClaude claude =
      headlessClaude().build(runner, mock(UsageTracker.class), mock(ReadOnlyTools.class));

  @Nested
  class Failures {

    @Test
    void readAnErrorEndedWithNoResultNamesWhatEndedIt() {
      FakeProcesses runner =
          new FakeProcesses()
              .answering(
                  new Processes.Result(
                      0,
                      """
                      {"type":"result","is_error":true,"subtype":"error_during_execution","result":""}\
                      """,
                      ""));

      var answer =
          headlessClaude()
              .build(runner, mock(UsageTracker.class), mock(ReadOnlyTools.class))
              .read(
                  "Read ABC-42.",
                  TicketRead.SCHEMA.json(),
                  "ABC-42",
                  AssistantCallKind.TICKET_READ);

      assertThat(answer.failure()).isEqualTo("errored: error_during_execution");
    }

    @Test
    void readWhoseCommandStoppedWithJagtIsNoFailure() {
      runner.failing(new Processes.Stopped(List.of("claude")));

      org.assertj.core.api.Assertions.assertThatThrownBy(() ->
              claude.read(
                  "Read ABC-42.",
                  TicketRead.SCHEMA.json(),
                  "ABC-42",
                  AssistantCallKind.TICKET_READ))
          .isInstanceOf(Processes.Stopped.class);
    }

    @Test
    void failedCallHandsTheCallerTheCliErrorTextBesideTheExit() {
      FakeProcesses runner =
          new FakeProcesses()
              .answering(
                  new Processes.Result(
                      1,
                      "{\"type\":\"result\",\"is_error\":true,\"result\":\"Not logged in\"}",
                      ""));

      var answer =
          headlessClaude()
              .build(runner, mock(UsageTracker.class), mock(ReadOnlyTools.class))
              .read(
                  "Read ABC-42.",
                  TicketRead.SCHEMA.json(),
                  "ABC-42",
                  AssistantCallKind.TICKET_READ);

      assertThat(answer.failure()).isEqualTo("exit 1: Not logged in");
    }

    @Test
    void failedCallLogsTheCliErrorTextNotTheEnvelopeCountersThatPrecedeIt() {
      FakeProcesses runner =
          new FakeProcesses()
              .answering(
                  new Processes.Result(
                      1,
                      """
                      {"type":"result","is_error":true,"duration_api_ms":0,"total_cost_usd":0,\
                      "usage":{"input_tokens":0,"output_tokens":0,"cache_creation_input_tokens":0,\
                      "cache_read_input_tokens":0},"result":"Not logged in"}\
                      """,
                      ""));
      try (FakeLogCapture log = new FakeLogCapture(HeadlessReplies.class)) {
        headlessClaude()
            .build(runner, mock(UsageTracker.class), mock(ReadOnlyTools.class))
            .read(
                "Read ABC-42.", TicketRead.SCHEMA.json(), "ABC-42", AssistantCallKind.TICKET_READ);

        assertThat(log.events())
            .filteredOn(event -> "assistant call failed".equals(event.getMessage()))
            .flatExtracting(event ->
                event.getKeyValuePairs().stream().map(pair -> pair.key + "=" + pair.value).toList())
            .contains("cause=Not logged in");
      }
    }

    @Test
    void callThatReachesTheSpendCeilingFailsNamingItInsteadOfAnsweringEmpty() {
      FakeProcesses runner =
          new FakeProcesses()
              .answering(
                  new Processes.Result(
                      1,
                      """
                      {"type":"result","subtype":"error_max_budget_usd","is_error":true,\
                      "errors":["Reached maximum budget ($0.70)"],"total_cost_usd":0.71}\
                      """,
                      ""));

      var answer =
          headlessClaude()
              .build(runner, mock(UsageTracker.class), mock(ReadOnlyTools.class))
              .read(
                  "Read ABC-42.",
                  TicketRead.SCHEMA.json(),
                  "ABC-42",
                  AssistantCallKind.TICKET_READ);

      assertThat(answer.facts()).isEmpty();
      assertThat(answer.failure()).startsWith("spend ceiling reached");
    }

    @Test
    void callThatExitsWithoutAnEnvelopeFailsNamingItsCauseInsteadOfAnsweringEmpty() {
      FakeProcesses runner =
          new FakeProcesses().answering(new Processes.Result(2, "", "claude: not logged in"));

      var answer =
          headlessClaude()
              .build(runner, mock(UsageTracker.class), mock(ReadOnlyTools.class))
              .read(
                  "Read ABC-42.",
                  TicketRead.SCHEMA.json(),
                  "ABC-42",
                  AssistantCallKind.TICKET_READ);

      assertThat(answer.facts()).isEmpty();
      assertThat(answer.failure()).isEqualTo("exit 2: claude: not logged in");
    }

    @Test
    void callThatExitsWithOnlyPlainStdoutFailsNamingThatText() {
      FakeProcesses runner =
          new FakeProcesses().answering(new Processes.Result(2, "Service unavailable", ""));

      var answer =
          headlessClaude()
              .build(runner, mock(UsageTracker.class), mock(ReadOnlyTools.class))
              .read(
                  "Read ABC-42.",
                  TicketRead.SCHEMA.json(),
                  "ABC-42",
                  AssistantCallKind.TICKET_READ);

      assertThat(answer.failure()).isEqualTo("exit 2: Service unavailable");
    }

    @Test
    void callThatNeverReturnedFailsNamingWhyAndBooksNoCost() {
      FakeProcesses runner =
          new FakeProcesses().failing(new Processes.CommandFailed("Command timed out after PT2M"));

      var answer =
          headlessClaude()
              .build(runner, mock(UsageTracker.class), mock(ReadOnlyTools.class))
              .read(
                  "Read ABC-42.",
                  TicketRead.SCHEMA.json(),
                  "ABC-42",
                  AssistantCallKind.TICKET_READ);

      assertThat(answer.facts()).isEmpty();
      assertThat(answer.failure()).isEqualTo("did not return: Command timed out after PT2M");
      assertThat(answer.usage()).isEqualTo(TokenUsage.NONE);
    }
  }

  @Nested
  class Usage {

    @Test
    void reportsTheCostOfCallTheModelAnsweredWithAnError() {
      runner.answering(
          new Processes.Result(
              0,
              """
              {"type":"result","is_error":true,"total_cost_usd":0.12,
               "usage":{"input_tokens":5,"cache_creation_input_tokens":25000,\
              "cache_read_input_tokens":0,"output_tokens":40},
               "result":"the tracker MCP is not available"}\
              """,
              ""));

      var answer =
          claude.read(
              "Read https://host/mr/9.",
              ReviewRead.SCHEMA.json(),
              "https://host/mr/9",
              AssistantCallKind.REVIEW_SWEEP);

      assertThat(answer.facts()).isEmpty();
      assertThat(answer.usage()).isEqualTo(TokenUsage.ofCall(25_005, 0, 40, 0.12).asStart());
    }

    @Test
    void booksCallUnderItsKindEvenWhenItsReadCameBackUnreadable() {
      FakeProcesses runner =
          new FakeProcesses()
              .answering(
                  new Processes.Result(
                      0,
                      """
                      {"total_cost_usd":0.06,"usage":{"input_tokens":31000,"output_tokens":40},
                       "structured_output":{"exists":false,"failure":"no tracker MCP tool"}}\
                      """,
                      ""));
      UsageTracker usage = mock(UsageTracker.class);

      headlessClaude()
          .build(runner, usage, mock(ReadOnlyTools.class))
          .read("Read ABC-42.", TicketRead.SCHEMA.json(), "ABC-42", AssistantCallKind.TICKET_READ);

      verify(usage).record(AssistantCallKind.TICKET_READ, TokenUsage.ofCall(31_000, 0, 40, 0.06));
    }

    @Test
    void countsCacheWritesAsFreshInputAndCacheReadsApart() {
      var envelope =
          new JsonMapper()
              .readTree(
                  """
                  {"total_cost_usd":0.4,"usage":{"input_tokens":4,"cache_creation_input_tokens":38441,
                   "cache_read_input_tokens":38395,"output_tokens":60}}\
                  """);

      TokenUsage usage = EnvelopeUsage.of(envelope);

      assertThat(usage.calls()).isEqualTo(1);
      assertThat(usage.inputTokens()).isEqualTo(38_445);
      assertThat(usage.cachedInputTokens()).isEqualTo(38_395);
      assertThat(usage.outputTokens()).isEqualTo(60);
      assertThat(usage.costUsd()).isEqualTo(0.4);
    }

    @Test
    void reportsNoUsageRatherThanZerosWhenTheOutputCarriesNoUsageBlock() {
      var envelope = new JsonMapper().readTree("{\"result\":\"{}\"}");

      assertThat(EnvelopeUsage.of(envelope)).isEqualTo(TokenUsage.NONE);
    }

    @Test
    void warnsWithTheDeniedCallsPerKindWhenTheReadWasDeniedCallAndAnsweredAnyway() {
      FakeProcesses runner =
          new FakeProcesses()
              .answering(
                  new Processes.Result(
                      0,
                      "{\"structured_output\":{\"exists\":false},\"permission_denials\":["
                          + "{\"tool_name\":\"Bash\"},{\"tool_name\":\"Bash\"},"
                          + "{\"tool_name\":\"Glob\"},{\"tool_name\":\"Grep\"}]}",
                      ""));
      try (FakeLogCapture log = new FakeLogCapture(HeadlessReplies.class)) {
        headlessClaude()
            .build(runner, mock(UsageTracker.class), mock(ReadOnlyTools.class))
            .read(
                "Read ABC-42.", TicketRead.SCHEMA.json(), "ABC-42", AssistantCallKind.TICKET_READ);

        assertThat(log.events())
            .filteredOn(event -> "assistant tool calls denied".equals(event.getMessage()))
            .extracting(
                ILoggingEvent::getLevel,
                event ->
                    event.getKeyValuePairs().stream()
                        .filter(pair -> !"cause".equals(pair.key) && !"ref".equals(pair.key))
                        .map(pair -> pair.key + "=" + pair.value)
                        .toList())
            .containsExactly(tuple(Level.WARN, List.of("bash=2", "glob=1", "grep=1")));
      }
    }

    @Test
    void countsCallColdWhenItsCacheReadIsZero() {
      var envelope =
          new JsonMapper()
              .readTree(
                  """
                  {"usage":{"input_tokens":4,"cache_creation_input_tokens":30000,
                   "cache_read_input_tokens":0,"output_tokens":60}}\
                  """);

      assertThat(EnvelopeUsage.of(envelope).coldStarts()).isEqualTo(1);
    }

    @Test
    void countsCallInNeitherStartCountWhenItsUsageHasNoCacheFields() {
      var envelope =
          new JsonMapper().readTree("{\"usage\":{\"input_tokens\":4,\"output_tokens\":60}}");

      assertThat(EnvelopeUsage.of(envelope).measuredStarts()).isZero();
    }

    @Test
    void warnsWhereCallReportedNoUsageSoItsCostIsKnownToBeUnaccounted() {
      FakeProcesses runner =
          new FakeProcesses()
              .answering(new Processes.Result(0, "{\"structured_output\":{\"exists\":false}}", ""));
      try (FakeLogCapture log = new FakeLogCapture(HeadlessReplies.class)) {
        headlessClaude()
            .build(runner, mock(UsageTracker.class), mock(ReadOnlyTools.class))
            .read(
                "Read ABC-42.", TicketRead.SCHEMA.json(), "ABC-42", AssistantCallKind.TICKET_READ);

        assertThat(log.events())
            .filteredOn(event -> "assistant call reported no usage".equals(event.getMessage()))
            .extracting(ILoggingEvent::getLevel)
            .containsExactly(Level.WARN);
      }
    }

    @Test
    void countsAnEnvelopeThatReportsNoCostAsUnpricedNotAsFree() {
      var envelope =
          new JsonMapper().readTree("{\"usage\":{\"input_tokens\":4,\"output_tokens\":60}}");

      assertThat(EnvelopeUsage.of(envelope).costIsLowerBound()).isTrue();
    }
  }

  @Nested
  class PromptSize {

    @Test
    void tokenLineCarriesThePromptSizeOfTheCall() {
      FakeProcesses runner =
          new FakeProcesses()
              .answering(
                  new Processes.Result(
                      0,
                      "{\"structured_output\":{\"exists\":false},\"num_turns\":1,"
                          + "\"usage\":{\"input_tokens\":4,\"output_tokens\":6}}",
                      ""));
      try (FakeLogCapture log = new FakeLogCapture(HeadlessReplies.class)) {
        headlessClaude()
            .build(runner, mock(UsageTracker.class), mock(ReadOnlyTools.class))
            .read(
                "Read ABC-42.", TicketRead.SCHEMA.json(), "ABC-42", AssistantCallKind.TICKET_READ);

        assertThat(log.events())
            .filteredOn(event -> "assistant call tokens".equals(event.getMessage()))
            .flatExtracting(ILoggingEvent::getKeyValuePairs)
            .filteredOn(pair -> "promptChars".equals(pair.key))
            .extracting(pair -> pair.value)
            .containsExactly(12);
      }
    }

    @Test
    void tokenLineSumsThePromptAndTheAppendedSystemPrompt() {
      FakeProcesses runner =
          new FakeProcesses()
              .answering(
                  new Processes.Result(
                      0,
                      "{\"num_turns\":1,\"usage\":{\"input_tokens\":4,\"output_tokens\":6}}",
                      ""));
      try (FakeLogCapture log = new FakeLogCapture(HeadlessReplies.class)) {
        headlessClaude()
            .build(runner, mock(UsageTracker.class), mock(ReadOnlyTools.class))
            .run(
                java.nio.file.Path.of("."),
                java.time.Duration.ofMinutes(1),
                List.of(
                    "claude", "Review ABC-42.", "-p", "--append-system-prompt", "Rules of review."),
                new dev.jagt.orchestrator.service.gate.ReadScopes.ReadScope(
                    List.of(), List.of(), false),
                AssistantCallKind.TICKET_READ,
                "ABC-42");

        assertThat(log.events())
            .filteredOn(event -> "assistant call tokens".equals(event.getMessage()))
            .flatExtracting(ILoggingEvent::getKeyValuePairs)
            .filteredOn(pair -> "promptChars".equals(pair.key))
            .extracting(pair -> pair.value)
            .containsExactly(30);
      }
    }
  }

  @Nested
  @Tag("scenario:unpriced-cost/a-call-line-names-its-model")
  class ModelOnTokenLine {

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
          "{\"model-small\":{\"costUSD\":0.01},\"model-large\":{\"costUSD\":0.5},"
              + "\"model-mid\":{\"costUSD\":0.2}}|model-large",
          "{}|unknown"
        })
    void tokenLineNamesTheModelThatCostTheMostOrUnknown(String modelUsage, String expected) {
      FakeProcesses runner =
          new FakeProcesses()
              .answering(
                  new Processes.Result(
                      0,
                      "{\"structured_output\":{\"exists\":false},\"num_turns\":1,"
                          + "\"usage\":{\"input_tokens\":4,\"output_tokens\":6},\"modelUsage\":"
                          + modelUsage
                          + "}",
                      ""));
      HeadlessClaude headless =
          headlessClaude().build(runner, mock(UsageTracker.class), mock(ReadOnlyTools.class));
      try (FakeLogCapture log = new FakeLogCapture(HeadlessReplies.class)) {
        headless.read(
            "Read ABC-42.", TicketRead.SCHEMA.json(), "ABC-42", AssistantCallKind.TICKET_READ);

        ILoggingEvent line =
            log.events().stream()
                .filter(event -> "assistant call tokens".equals(event.getMessage()))
                .findFirst()
                .orElseThrow();
        assertThat(line.getKeyValuePairs())
            .extracting(pair -> pair.key, pair -> pair.value)
            .contains(tuple("model", expected));
      }
    }
  }
}
