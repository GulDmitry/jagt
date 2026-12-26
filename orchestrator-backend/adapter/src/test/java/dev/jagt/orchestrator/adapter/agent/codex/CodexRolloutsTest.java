package dev.jagt.orchestrator.adapter.agent.codex;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Set;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CodexRolloutsTest {

  @Test
  void namesTheNewestRolloutAcrossDayDirectories(@TempDir Path home) throws Exception {
    Path older =
        Files.createDirectories(home.resolve("sessions/2026/11/05")).resolve("rollout-a.jsonl");
    Path newer =
        Files.createDirectories(home.resolve("sessions/2026/11/06")).resolve("rollout-b.jsonl");
    Files.setLastModifiedTime(
        Files.writeString(older, "{}"), FileTime.fromMillis(1_700_000_000_000L));
    Files.setLastModifiedTime(
        Files.writeString(newer, "{}"), FileTime.fromMillis(1_700_000_600_000L));

    assertThat(CodexRollouts.newest(home)).isEqualTo(new Reading.Read<>(newer));
  }

  @Test
  void namesNoneWhereTheHomeHoldsNoSessions(@TempDir Path home) {
    assertThat(CodexRollouts.newest(home)).isEqualTo(new Reading.Gone<>());
  }

  @Test
  @Tag("scenario:principles/a-session-record-that-cannot-be-read")
  void namesUnreadableWhereTheSessionsCannotBeWalked(@TempDir Path home) throws Exception {
    Path sessions = Files.createDirectories(home.resolve("sessions"));
    Files.setPosixFilePermissions(sessions, Set.of());

    try {
      assertThat(CodexRollouts.newest(home))
          .isEqualTo(new Reading.Unreadable<>(Observation.Cause.FAILED));
    } finally {
      Files.setPosixFilePermissions(sessions, PosixFilePermissions.fromString("rwx------"));
    }
  }
}
