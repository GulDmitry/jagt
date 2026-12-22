package dev.jagt.orchestrator.adapter.agent.log;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** The whole lines of a session log's last bytes, so a long task's read holds no whole file. */
public final class SessionLogEnd {

  private SessionLogEnd() {}

  public static String lastLines(Path sessionLog, int maxBytes) throws IOException {
    long start = Math.max(0, Files.size(sessionLog) - maxBytes);
    try (InputStream in = Files.newInputStream(sessionLog)) {
      in.skipNBytes(start);
      String text = new String(in.readNBytes(maxBytes), StandardCharsets.UTF_8);
      return start == 0 ? text : text.substring(text.indexOf('\n') + 1);
    }
  }
}
