package dev.jagt.gradle.waitreport;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AgentActivityTest {

  private static final String CALL =
      """
      {"type":"assistant","timestamp":"%s","message":{"content":[\
      {"type":"tool_use","id":"%s","name":"%s"}]}}
      """;
  private static final String RESULT =
      """
      {"type":"user","timestamp":"%s","message":{"content":[\
      {"type":"tool_result","tool_use_id":"%s"}]}}
      """;
  private static final String TEXT =
      """
      {"type":"assistant","timestamp":"%s","message":{"content":[{"type":"text"}]}}
      """;

  @Test
  void countsModelGapsUpToFiveMinutesAndShellCallsUpToThirtyMinutes(@TempDir Path dir)
      throws Exception {
    Path log = dir.resolve("a.jsonl");
    Files.writeString(
        log,
        CALL.formatted("2026-12-19T12:00:00Z", "c1", "Bash")
            + RESULT.formatted("2026-12-19T12:00:10Z", "c1")
            + TEXT.formatted("2026-12-19T12:01:10Z")
            + TEXT.formatted("2026-12-19T12:30:00Z")
            + CALL.formatted("2026-12-19T13:00:00Z", "c2", "Bash")
            + RESULT.formatted("2026-12-19T13:20:00Z", "c2"));

    AgentActivity activity = AgentActivity.of(List.of(log));

    assertThat(activity.activeMillis()).isEqualTo(1_270_000);
    assertThat(activity.shellMillis()).isEqualTo(1_210_000);
  }

  @Test
  void dropsToolCallOverThirtyMinutesAndKeepsOtherToolsOutOfShellTime(@TempDir Path dir)
      throws Exception {
    Path log = dir.resolve("a.jsonl");
    Files.writeString(
        log,
        CALL.formatted("2026-12-19T12:00:00Z", "c1", "Bash")
            + RESULT.formatted("2026-12-19T12:31:00Z", "c1")
            + CALL.formatted("2026-12-19T13:00:00Z", "c2", "Read")
            + RESULT.formatted("2026-12-19T13:10:00Z", "c2"));

    AgentActivity activity = AgentActivity.of(List.of(log));

    assertThat(activity.activeMillis()).isEqualTo(600_000);
    assertThat(activity.shellMillis()).isZero();
  }

  @Test
  void countsTimeOnceWhenTwoLogsOverlapAndNamesMissingLog(@TempDir Path dir) throws Exception {
    Path first = dir.resolve("a.jsonl");
    Path second = dir.resolve("b.jsonl");
    Files.writeString(
        first, TEXT.formatted("2026-12-19T12:00:00Z") + TEXT.formatted("2026-12-19T12:03:00Z"));
    Files.writeString(
        second, TEXT.formatted("2026-12-19T12:01:00Z") + TEXT.formatted("2026-12-19T12:04:00Z"));

    AgentActivity activity = AgentActivity.of(List.of(first, second, dir.resolve("gone.jsonl")));

    assertThat(activity.activeMillis()).isEqualTo(240_000);
    assertThat(activity.logsRead()).isEqualTo(2);
    assertThat(activity.logsMissing()).isEqualTo(1);
  }
}
