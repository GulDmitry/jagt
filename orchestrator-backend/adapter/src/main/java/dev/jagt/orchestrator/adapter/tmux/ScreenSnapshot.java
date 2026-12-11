package dev.jagt.orchestrator.adapter.tmux;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** A captured pane as the terminal bytes that redraw it: clear, the lines, the cursor. */
final class ScreenSnapshot {

  private static final String CLEAR = "\u001b[2J\u001b[H";

  private ScreenSnapshot() {}

  static byte[] of(List<String> lines, String cursor) {
    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    bytes.writeBytes(CLEAR.getBytes(StandardCharsets.US_ASCII));
    bytes.writeBytes(String.join("\r\n", lines).getBytes(StandardCharsets.UTF_8));
    bytes.writeBytes(cursor.getBytes(StandardCharsets.US_ASCII));
    return bytes.toByteArray();
  }
}
