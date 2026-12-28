package dev.jagt.orchestrator.service.usage;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.spi.ILoggingEvent;
import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import dev.jagt.orchestrator.testing.FakeHost;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.json.JsonMapper;

class UsageLedgerTest {

  @TempDir private Path root;

  private UsageLedger ledger;

  @BeforeEach
  void keepsTheLedgerUnderTheTempRoot() {
    ledger =
        new UsageLedger(
            new JsonMapper(),
            new OrchestratorPaths(
                    OrchestratorProperties.defaults()
                        .withRoot(root.toString())
                        .withData(root.toString())
                        .withStateFile(root.resolve("state.json").toString()),
                    FakeHost.machine())
                .recordPaths(),
            Clock.fixed(Instant.parse("2026-10-13T10:00:00Z"), ZoneOffset.UTC));
  }

  @Test
  void sumsDaysCallsOfOneKindIntoOneLine() throws Exception {

    ledger.add(AssistantCallKind.MASTER_REVIEW, TokenUsage.ofCall(40_000, 0, 900, 0.30));
    ledger.add(AssistantCallKind.MASTER_REVIEW, TokenUsage.ofCall(2_000, 50_000, 800, 0.05));

    assertThat(Files.readAllLines(root.resolve("records/usage-by-day.jsonl")))
        .singleElement()
        .asString()
        .contains(
            "\"period\":\"2026-10-13\"",
            "\"kind\":\"MASTER_REVIEW\"",
            "\"calls\":2",
            "\"cachedInputTokens\":50000");
  }

  @Test
  void foldsDaysPastNinetyIntoTheirMonthSoTheFileStaysBounded() throws Exception {
    Files.createDirectories(root.resolve("records"));
    Files.writeString(
        root.resolve("records/usage-by-day.jsonl"),
        """
        {"period":"2026-06-02","kind":"ROUTE","usage":{"calls":1,"inputTokens":100,"cachedInputTokens":0,"outputTokens":0,"costUsd":0,"coldStarts":0,"warmStarts":0}}
        {"period":"2026-06-20","kind":"ROUTE","usage":{"calls":2,"inputTokens":300,"cachedInputTokens":0,"outputTokens":0,"costUsd":0,"coldStarts":0,"warmStarts":0}}
        """);

    ledger.add(AssistantCallKind.MASTER_REVIEW, TokenUsage.ofCall(1_000, 0, 10, 0.01));

    assertThat(Files.readAllLines(root.resolve("records/usage-by-day.jsonl")))
        .hasSize(2)
        .first()
        .asString()
        .contains("\"period\":\"2026-06\"", "\"calls\":3", "\"inputTokens\":400");
  }

  @Test
  void keepsTheDearestSingleCallOfTheDay() throws Exception {

    ledger.add(AssistantCallKind.MASTER_REVIEW, TokenUsage.ofCall(40_000, 0, 900, 0.30));
    ledger.add(AssistantCallKind.MASTER_REVIEW, TokenUsage.ofCall(2_000, 0, 800, 0.05));

    assertThat(Files.readAllLines(root.resolve("records/usage-by-day.jsonl")))
        .singleElement()
        .asString()
        .contains("\"costUsd\":0.35", "\"maxCallCostUsd\":0.3");
  }

  @Test
  void readsRowWrittenBeforeTheDearestCallWasKept() throws Exception {
    Files.createDirectories(root.resolve("records"));
    Files.writeString(
        root.resolve("records/usage-by-day.jsonl"),
        """
        {"period":"2026-10-13","kind":"ROUTE","usage":{"calls":2,"inputTokens":300,"cachedInputTokens":0,"outputTokens":0,"costUsd":0.5,"coldStarts":0,"warmStarts":0}}
        """);

    ledger.add(AssistantCallKind.ROUTE, TokenUsage.ofCall(1_000, 0, 10, 0.07));

    assertThat(Files.readAllLines(root.resolve("records/usage-by-day.jsonl")))
        .singleElement()
        .asString()
        .contains("\"calls\":3", "\"maxCallCostUsd\":0.07");
  }

  @ParameterizedTest
  @CsvSource({
    "2026-07-16, 2026-07-16",
    "2026-07-15, 2026-07",
    "2024-10-14, 2024-10",
    "2024-10-13, 2024"
  })
  void namesTheDayItsMonthOrItsYearByItsAge(LocalDate day, String period) {
    assertThat(UsageLedger.period(day, LocalDate.parse("2026-10-13"))).isEqualTo(period);
  }

  @Test
  void keepsLineItCannotReadRatherThanDroppingItOnEveryCall() throws Exception {
    Files.createDirectories(root.resolve("records"));
    Files.writeString(
        root.resolve("records/usage-by-day.jsonl"),
        "{\"period\":\"2026-09-01\",\"kind\":\"GONE_KIND\"}\n");

    ledger.add(AssistantCallKind.ROUTE, TokenUsage.ofCall(1_000, 0, 10, 0.01));
    ledger.add(AssistantCallKind.ROUTE, TokenUsage.ofCall(1_000, 0, 10, 0.01));

    assertThat(Files.readAllLines(root.resolve("records/usage-by-day.jsonl")))
        .contains("{\"period\":\"2026-09-01\",\"kind\":\"GONE_KIND\"}")
        .hasSize(2);
  }

  @Test
  void dropsBlankLineInsteadOfKeepingItAsOneItCannotRead() throws Exception {
    Files.createDirectories(root.resolve("records"));
    Files.writeString(root.resolve("records/usage-by-day.jsonl"), "\n\n");

    ledger.add(AssistantCallKind.MASTER_REVIEW, TokenUsage.ofCall(1_000, 0, 10, 0.01));

    assertThat(Files.readAllLines(root.resolve("records/usage-by-day.jsonl")))
        .singleElement()
        .asString()
        .contains("\"kind\":\"MASTER_REVIEW\"");
  }

  @Test
  void keepsTheUnpricedCallsOfDayInItsLine() throws Exception {

    ledger.add(AssistantCallKind.ROUTE, TokenUsage.ofUnpricedCall(1_000, 0, 10));
    ledger.add(AssistantCallKind.ROUTE, TokenUsage.ofUnpricedCall(1_000, 0, 10));

    assertThat(Files.readAllLines(root.resolve("records/usage-by-day.jsonl")))
        .singleElement()
        .asString()
        .contains("\"unpricedCalls\":2");
  }

  @Test
  void foldsTheEditMadeToTheFileBetweenTwoCalls() throws Exception {
    ledger.add(AssistantCallKind.ROUTE, TokenUsage.ofCall(1_000, 0, 10, 0.01));
    Files.writeString(
        root.resolve("records/usage-by-day.jsonl"),
        """
        {"period":"2026-10-12","kind":"ROUTE","usage":{"calls":5,"inputTokens":300,"cachedInputTokens":0,"outputTokens":0,"costUsd":0.5,"coldStarts":0,"warmStarts":0}}
        """);

    ledger.add(AssistantCallKind.ROUTE, TokenUsage.ofCall(1_000, 0, 10, 0.07));

    assertThat(Files.readAllLines(root.resolve("records/usage-by-day.jsonl")))
        .hasSize(2)
        .first()
        .asString()
        .contains("\"period\":\"2026-10-12\"", "\"calls\":5");
  }

  @Nested
  class Unwritten {

    @Test
    void warnsAndGoesOnWhereTheLedgerCannotBeWritten() throws Exception {
      Files.createDirectories(root.resolve("records/usage-by-day.jsonl"));

      try (FakeLogCapture log = new FakeLogCapture(UsageLedger.class)) {
        ledger.add(AssistantCallKind.ROUTE, TokenUsage.ofCall(1_000, 0, 10, 0.01));

        assertThat(log.events())
            .singleElement()
            .extracting(ILoggingEvent::getFormattedMessage)
            .isEqualTo("usage not recorded");
      }
    }
  }
}
