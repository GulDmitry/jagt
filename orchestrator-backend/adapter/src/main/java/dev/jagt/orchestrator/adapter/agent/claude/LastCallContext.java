package dev.jagt.orchestrator.adapter.agent.claude;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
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

  /** Empty where the log is unreadable or its tail holds no call. */
  static OptionalLong of(Path sessionLog) {
    String[] lines;
    try {
      lines = tail(sessionLog).split("\n");
    } catch (IOException e) {
      log.atDebug()
          .setMessage("session log unread")
          .addKeyValue("file", sessionLog)
          .addKeyValue("cause", e.toString())
          .log();
      return OptionalLong.empty();
    }
    for (int at = lines.length - 1; at >= 0; at--) {
      OptionalLong context = contextOf(lines[at]);
      if (context.isPresent()) {
        return context;
      }
    }
    return OptionalLong.empty();
  }

  private static String tail(Path sessionLog) throws IOException {
    try (FileChannel channel = FileChannel.open(sessionLog, StandardOpenOption.READ)) {
      long start = Math.max(0, channel.size() - TAIL_BYTES);
      ByteBuffer buffer = ByteBuffer.allocate((int) (channel.size() - start));
      channel.read(buffer, start);
      String text = new String(buffer.array(), StandardCharsets.UTF_8);
      return start == 0 ? text : text.substring(text.indexOf('\n') + 1);
    }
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
