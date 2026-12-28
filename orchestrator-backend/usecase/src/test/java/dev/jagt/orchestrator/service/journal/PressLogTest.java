package dev.jagt.orchestrator.service.journal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.declared.RunProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.service.journal.PressLog.Interaction;
import dev.jagt.orchestrator.testing.FakeHost;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.json.JsonMapper;

class PressLogTest {

  private static final long NOW = 1_800_000_000_000L;

  @TempDir private Path dir;

  @Tag("scenario:config-keys/an-unset-interaction-log-still-records")
  @Test
  void writesOneLinePerPress() throws IOException {
    Path file = dir.resolve("records/interactions.jsonl");
    PressLog presses =
        new PressLog(
            new JsonMapper(),
            new OrchestratorPaths(
                    OrchestratorProperties.defaults()
                        .withRoot(dir.toString())
                        .withData(dir.toString()),
                    FakeHost.machine())
                .recordPaths(),
            new RunProperties(null, null, null, null));

    presses.record(
        List.of(
            new Interaction(NOW, "action:ship", "REVIEW_PENDING"),
            new Interaction(NOW, "id:open-palette", null)),
        NOW);

    assertThat(Files.readAllLines(file))
        .containsExactly(
            "{\"at\":1800000000000,\"control\":\"action:ship\",\"status\":\"REVIEW_PENDING\"}",
            "{\"at\":1800000000000,\"control\":\"id:open-palette\",\"status\":null}");
  }

  @Test
  void rollsIntoOneArchiveReplacingTheLastWhenPastItsCeiling() throws IOException {
    Path file = dir.resolve("records/interactions.jsonl");
    Files.createDirectories(dir.resolve("records"));
    Files.writeString(dir.resolve("records/interactions.jsonl.1"), "older archive\n");
    Files.writeString(file, "#".repeat(1024 * 1024));
    PressLog presses =
        new PressLog(
            new JsonMapper(),
            new OrchestratorPaths(
                    OrchestratorProperties.defaults()
                        .withRoot(dir.toString())
                        .withData(dir.toString()),
                    FakeHost.machine())
                .recordPaths(),
            new RunProperties(null, true, null, null));

    presses.record(List.of(new Interaction(NOW, "action:deploy", "APPROVED")), NOW);

    assertThat(file).doesNotExist();
    assertThat(Files.readString(dir.resolve("records/interactions.jsonl.1")))
        .contains("action:deploy")
        .doesNotContain("older");
  }

  @ParameterizedTest
  @CsvSource({
    "'Ship it', REVIEW_PENDING, 1800000000000",
    "action:ship, 'ABC-42', 1800000000000",
    "action:ship, REVIEW_PENDING, 1700000000000"
  })
  void refusesTheWholeBatchWhenOnePressCarriesMoreThanControlAndStatus(
      String control, String status, long at) {
    Path file = dir.resolve("records/interactions.jsonl");
    PressLog presses =
        new PressLog(
            new JsonMapper(),
            new OrchestratorPaths(
                    OrchestratorProperties.defaults()
                        .withRoot(dir.toString())
                        .withData(dir.toString()),
                    FakeHost.machine())
                .recordPaths(),
            new RunProperties(null, true, null, null));

    assertThatThrownBy(() ->
            presses.record(
                List.of(
                    new Interaction(NOW, "action:done", null),
                    new Interaction(at, control, status)),
                NOW))
        .isInstanceOf(IllegalArgumentException.class);
    assertThat(file).doesNotExist();
  }

  @Test
  void refusesBatchHoldingMoreThanFiftyPresses() {
    PressLog presses =
        new PressLog(
            new JsonMapper(),
            new OrchestratorPaths(
                    OrchestratorProperties.defaults()
                        .withRoot(dir.toString())
                        .withData(dir.toString()),
                    FakeHost.machine())
                .recordPaths(),
            new RunProperties(null, true, null, null));

    assertThatThrownBy(
            () -> presses.record(Collections.nCopies(51, new Interaction(NOW, "flag", null)), NOW))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void acceptsBatchOfExactlyFiftyPresses() throws IOException {
    PressLog presses =
        new PressLog(
            new JsonMapper(),
            new OrchestratorPaths(
                    OrchestratorProperties.defaults()
                        .withRoot(dir.toString())
                        .withData(dir.toString()),
                    FakeHost.machine())
                .recordPaths(),
            new RunProperties(null, true, null, null));

    presses.record(Collections.nCopies(50, new Interaction(NOW, "flag", null)), NOW);

    assertThat(Files.readAllLines(dir.resolve("records/interactions.jsonl"))).hasSize(50);
  }

  @Test
  void acceptsPressDatedExactlyDayBeforeNow() {
    PressLog presses =
        new PressLog(
            new JsonMapper(),
            new OrchestratorPaths(
                    OrchestratorProperties.defaults()
                        .withRoot(dir.toString())
                        .withData(dir.toString()),
                    FakeHost.machine())
                .recordPaths(),
            new RunProperties(null, true, null, null));

    presses.record(List.of(new Interaction(NOW - 24L * 60 * 60 * 1000, "flag", null)), NOW);

    assertThat(dir.resolve("records/interactions.jsonl")).exists();
  }

  @Test
  void writesNothingWhenSwitchedOff() {
    Path file = dir.resolve("records/interactions.jsonl");
    PressLog presses =
        new PressLog(
            new JsonMapper(),
            new OrchestratorPaths(
                    OrchestratorProperties.defaults()
                        .withRoot(dir.toString())
                        .withData(dir.toString()),
                    FakeHost.machine())
                .recordPaths(),
            new RunProperties(null, false, null, null));

    presses.record(List.of(new Interaction(NOW, "action:ship", null)), NOW);

    assertThat(file).doesNotExist();
  }

  @Test
  void refusesBatchHoldingAnEmptyEntry() {
    PressLog presses =
        new PressLog(
            new JsonMapper(),
            new OrchestratorPaths(
                    OrchestratorProperties.defaults()
                        .withRoot(dir.toString())
                        .withData(dir.toString()),
                    FakeHost.machine())
                .recordPaths(),
            new RunProperties(null, true, null, null));

    assertThatThrownBy(() ->
            presses.record(java.util.Arrays.asList(new Interaction(NOW, "flag", null), null), NOW))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
