package dev.jagt.orchestrator.task.text;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public final class AtomicFiles {

  private AtomicFiles() {}

  public static void write(Path file, String content) throws IOException {
    write(file, content.getBytes(StandardCharsets.UTF_8));
  }

  public static void write(Path file, byte[] content) throws IOException {
    Path parent = Files.createDirectories(file.toAbsolutePath().getParent());
    Path temp = Files.createTempFile(parent, ".atomic", ".tmp");
    try {
      Files.write(temp, content);
      Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
    } catch (IOException failed) {
      try {
        Files.deleteIfExists(temp);
      } catch (IOException cleanup) {
        failed.addSuppressed(cleanup);
      }
      throw failed;
    }
  }

  /** The file as it stands plus the lines, replaced whole, so a reader never meets half a line. */
  public static void append(Path file, String lines) throws IOException {
    String held = Files.isRegularFile(file) ? Files.readString(file, StandardCharsets.UTF_8) : "";
    write(file, held + lines);
  }
}
