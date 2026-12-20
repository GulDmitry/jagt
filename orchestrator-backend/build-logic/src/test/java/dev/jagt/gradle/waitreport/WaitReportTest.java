package dev.jagt.gradle.waitreport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WaitReportTest {

  private static final Instant NOW = Instant.parse("2026-12-20T00:00:00Z");
  private static final long HOUR = 3_600_000;
  private static final long OPENED = NOW.toEpochMilli() - 24 * HOUR;
  private static final String STATE =
      """
      {"tasks": {"ABC-42": {"alias": "p1",
        "history": [{"status": "NEW", "at": %d}],
        "agentSpend": {"marks": {"/logs/one.jsonl": 10}},
        "waits": [
          {"since": %d, "until": %d, "why": "QUESTION"},
          {"since": %d, "until": %d, "why": "QUESTION"},
          {"since": %d, "until": %d, "why": "STOP"},
          {"since": %d, "until": 0, "why": "QUESTION"}]}}}
      """
          .formatted(
              OPENED,
              OPENED + HOUR,
              OPENED + 2 * HOUR,
              OPENED + 3 * HOUR,
              OPENED + 5 * HOUR,
              OPENED + 6 * HOUR,
              OPENED + 10 * HOUR,
              NOW.toEpochMilli() - HOUR / 2);

  @Test
  void sumsWaitsPerReasonWithTheOpenOneEndingNow(@TempDir Path dir) throws Exception {
    Path state = dir.resolve("state.json");
    Files.writeString(state, STATE);
    AgentActivity agent = new AgentActivity(2 * HOUR, HOUR, 1, 0);

    List<String> lines = new WaitReport(TaskRecord.read(state, "p1"), agent, NOW).lines();

    assertThat(lines)
        .containsExactly(
            "task ABC-42 (p1) at 2026-12-20T00:00:00Z",
            "wall clock    24.0 h",
            "agent active  2.0 h  (shell 1.0 h; model gaps up to 5 min, tool calls up to 30 min; 1 logs read, 0 missing)",
            "human wait    7.5 h",
            "  QUESTION 3 waits  3.5 h",
            "  STOP 1 waits  4.0 h",
            "unaccounted   14.5 h");
  }

  @Test
  void findsTheTaskByIdAndListsItsSessionLogs(@TempDir Path dir) throws Exception {
    Path state = dir.resolve("state.json");
    Files.writeString(state, STATE);

    TaskRecord record = TaskRecord.read(state, "ABC-42");

    assertThat(record.alias()).isEqualTo("p1");
    assertThat(record.logs()).containsExactly(Path.of("/logs/one.jsonl"));
  }

  @Test
  void failsNamingTheTaskWhenStateHoldsNone(@TempDir Path dir) throws Exception {
    Path state = dir.resolve("state.json");
    Files.writeString(state, STATE);

    assertThatThrownBy(() -> TaskRecord.read(state, "ABC-43"))
        .isInstanceOf(NoSuchElementException.class)
        .hasMessageContaining("ABC-43");
  }
}
