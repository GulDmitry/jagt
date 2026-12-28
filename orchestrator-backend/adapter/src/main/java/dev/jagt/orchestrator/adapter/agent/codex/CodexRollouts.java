package dev.jagt.orchestrator.adapter.agent.codex;

import dev.jagt.orchestrator.service.worktree.FileStamps;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;
import lombok.extern.slf4j.Slf4j;

/**
 * One {@code rollout-*.jsonl} per session under {@code <home>/sessions/YYYY/MM/DD}; the newest is
 * the one going.
 */
@Slf4j
final class CodexRollouts {

  private CodexRollouts() {}

  static Reading<Path> newest(Path codexHome) {
    Path sessions = codexHome.resolve("sessions");
    if (!Files.isDirectory(sessions)) {
      return new Reading.Gone<>();
    }
    try (Stream<Path> files = Files.walk(sessions, 4)) {
      return files
          .filter(CodexRollouts::isRollout)
          .max(Comparator.comparingLong(FileStamps::modified))
          .<Reading<Path>>map(Reading.Read::new)
          .orElseGet(Reading.Gone::new);
    } catch (IOException | UncheckedIOException unreadable) {
      log.atWarn()
          .setMessage("rollouts unreadable")
          .addKeyValue("path", sessions)
          .addKeyValue("cause", unreadable.toString())
          .addKeyValue("effect", "no rollout is followed")
          .log();
      return new Reading.Unreadable<>(Observation.Cause.FAILED);
    }
  }

  private static boolean isRollout(Path file) {
    String name = file.getFileName().toString();
    return name.startsWith("rollout-") && name.endsWith(".jsonl");
  }
}
