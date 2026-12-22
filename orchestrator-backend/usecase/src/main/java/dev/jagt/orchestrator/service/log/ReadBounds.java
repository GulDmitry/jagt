package dev.jagt.orchestrator.service.log;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** What a read of a growing record returns, kept within a byte or character bound. */
public final class ReadBounds {

  private ReadBounds() {}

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
