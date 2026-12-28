package dev.jagt.orchestrator.adapter.agent.claude;

import dev.jagt.orchestrator.service.log.ReadBounds;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import java.io.IOException;
import java.nio.file.Path;
import java.util.OptionalLong;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The tokens of context the newest model call of a session log was handed. */
@Slf4j
final class LastCallContext {

  private static final int TAIL_BYTES = 1024 * 1024;
  private static final JsonMapper MAPPER = JsonMapper.builder().build();

  private LastCallContext() {}

  /** Unreadable where the log failed to read, gone where its tail holds no call. */
  static Reading<Long> of(Path sessionLog) {
    String[] lines;
    try {
      lines = ReadBounds.lastLines(sessionLog, TAIL_BYTES).split("\n");
    } catch (IOException e) {
      log.atDebug()
          .setMessage("session log unread")
          .addKeyValue("file", sessionLog)
          .addKeyValue("cause", e.toString())
          .log();
      return new Reading.Unreadable<>(Observation.Cause.FAILED);
    }
    for (int at = lines.length - 1; at >= 0; at--) {
      OptionalLong context = contextOf(lines[at]);
      if (context.isPresent()) {
        return new Reading.Read<>(context.getAsLong());
      }
    }
    return new Reading.Gone<>();
  }

  private static OptionalLong contextOf(String line) {
    if (!line.contains("\"usage\"") || line.contains("\"isSidechain\":true")) {
      return OptionalLong.empty();
    }
    try {
      JsonNode usage = MAPPER.readTree(line).path("message").path("usage");
      long context =
          usage.path("input_tokens").asLong(0)
              + usage.path("cache_creation_input_tokens").asLong(0)
              + usage.path("cache_read_input_tokens").asLong(0);
      return context == 0 ? OptionalLong.empty() : OptionalLong.of(context);
    } catch (JacksonException e) {
      log.atDebug().setMessage("session log line unread").addKeyValue("cause", e.toString()).log();
      return OptionalLong.empty();
    }
  }
}
