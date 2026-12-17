package dev.jagt.orchestrator.adapter.tmux;

import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

/** The send-keys commands that type a text into a pane: ASCII as hex keys, the rest literally. */
final class TypedKeys {

  private static final int ASCII_END = 0x80;

  private TypedKeys() {}

  static List<String> commands(String pane, String text) {
    List<String> commands = new ArrayList<>();
    StringBuilder ascii = new StringBuilder();
    StringBuilder other = new StringBuilder();
    for (int at = 0; at < text.length(); at += Character.charCount(text.codePointAt(at))) {
      int point = text.codePointAt(at);
      if (point < ASCII_END) {
        flush(commands, pane, other, false);
        ascii.append(' ').append(HexFormat.of().toHexDigits((byte) point));
      } else {
        flush(commands, pane, ascii, true);
        other.appendCodePoint(point);
      }
    }
    flush(commands, pane, ascii, true);
    flush(commands, pane, other, false);
    return commands;
  }

  private static void flush(List<String> commands, String pane, StringBuilder run, boolean hex) {
    if (run.isEmpty()) {
      return;
    }
    commands.add(
        hex ? "send-keys -t " + pane + " -H" + run : "send-keys -t " + pane + " -l '" + run + "'");
    run.setLength(0);
  }
}
