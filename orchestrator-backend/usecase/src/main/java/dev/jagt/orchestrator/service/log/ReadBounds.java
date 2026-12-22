package dev.jagt.orchestrator.service.log;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** What a read of a growing record returns, kept within a byte or character bound. */
public final class ReadBounds {

  private static final int RECORD_BYTES = 64 * 1024;
  private static final int DESCRIPTION_CHARS = 300;

  private ReadBounds() {}

  /** The whole lines of a record file's last 64 KiB, oldest first. */
  public static List<String> recordLines(Path file) throws IOException {
    return lastLines(file, RECORD_BYTES).lines().toList();
  }

  /** The whole lines of a file's last bytes, so a read of a growing log holds no whole file. */
  public static String lastLines(Path file, int maxBytes) throws IOException {
    long start = Math.max(0, Files.size(file) - maxBytes);
    try (InputStream in = Files.newInputStream(file)) {
      in.skipNBytes(start);
      String text = new String(in.readNBytes(maxBytes), StandardCharsets.UTF_8);
      int firstWhole = text.indexOf('\n') + 1;
      return start == 0 ? text : firstWhole == 0 ? "" : text.substring(firstWhole);
    }
  }

  public static String newestLines(String text, int maxLines) {
    List<String> lines = text.lines().toList();
    return lines.size() <= maxLines
        ? text
        : "… "
            + (lines.size() - maxLines)
            + " earlier lines\n"
            + String.join("\n", lines.subList(lines.size() - maxLines, lines.size()));
  }

  /** A description written by a human, cut at 300 characters. */
  public static String description(String text) {
    return oldest(text, DESCRIPTION_CHARS);
  }

  public static String oldest(String text, int maxChars) {
    return text.length() <= maxChars
        ? text
        : text.substring(0, maxChars) + "… " + (text.length() - maxChars) + " more characters";
  }

  public static String newest(String text, int maxChars) {
    return text.length() <= maxChars
        ? text
        : "… "
            + (text.length() - maxChars)
            + " earlier characters\n"
            + text.substring(text.length() - maxChars);
  }
}
