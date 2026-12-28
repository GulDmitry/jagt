package dev.jagt.orchestrator.adapter.agent.log;

import dev.jagt.orchestrator.adapter.agent.TranscriptEntries;
import dev.jagt.orchestrator.service.log.ReadBounds;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;

/**
 * What was last said in a session log, read from the log's end so a long task keeps its heap flat.
 */
@Slf4j
public final class ConversationTail {

  /** The most of a log's end one read goes through. */
  public static final int TAIL_BYTES = 4 * 1024 * 1024;

  private ConversationTail() {}

  public static Reading<String> of(Path sessionLog, int maxChars, Set<String> typedByJagt) {
    Deque<String> kept = new ArrayDeque<>();
    int left = maxChars;
    try {
      List<String> lines = ReadBounds.lastLines(sessionLog, TAIL_BYTES).lines().toList();
      for (int at = lines.size() - 1; at >= 0 && left > 0; at--) {
        Optional<String> entry = TranscriptEntries.spoken(lines.get(at), typedByJagt);
        if (entry.isPresent()) {
          String text = entry.get();
          String fitted = text.length() > left ? text.substring(text.length() - left) : text;
          kept.addFirst(fitted);
          left -= fitted.length() + 1;
        }
      }
    } catch (IOException | JacksonException unreadable) {
      log.atWarn()
          .setMessage("conversation unreadable")
          .addKeyValue("path", sessionLog)
          .addKeyValue("cause", unreadable.toString())
          .log();
      return new Reading.Unreadable<>(Observation.Cause.FAILED);
    }
    return kept.isEmpty() ? new Reading.Gone<>() : new Reading.Read<>(String.join("\n", kept));
  }
}
