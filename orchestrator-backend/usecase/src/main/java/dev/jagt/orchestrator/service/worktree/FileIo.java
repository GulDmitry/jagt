package dev.jagt.orchestrator.service.worktree;

import dev.jagt.orchestrator.service.Causes;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.FileSystemUtils;

@Slf4j
public final class FileIo {

  private FileIo() {}

  /**
   * The file's content, or empty when it is not there — an absent relay file is the normal first
   * case.
   */
  public static java.util.Optional<String> read(Path file) {
    if (!Files.isRegularFile(file)) {
      return java.util.Optional.empty();
    }
    try {
      return java.util.Optional.of(Files.readString(file));
    } catch (IOException e) {
      log.atWarn()
          .setMessage("file read failed")
          .addKeyValue("path", file)
          .addKeyValue("cause", Causes.of(e))
          .log();
      return java.util.Optional.empty();
    }
  }

  /** Fails loudly: unlike a read, a write that did not happen is not something to shrug at. */
  public static void write(Path file, String content) {
    try {
      Files.writeString(file, content);
    } catch (IOException e) {
      throw new UncheckedIOException("Cannot write " + file, e);
    }
  }

  /** Fails loudly: a folder that stays is a task's leftover nobody else will delete. */
  public static void deleteTree(Path dir) {
    try {
      FileSystemUtils.deleteRecursively(dir);
    } catch (IOException e) {
      throw new UncheckedIOException("Cannot delete " + dir, e);
    }
  }

  static void copyAbsent(Path from, Path to) {
    if (!Files.exists(to)) {
      copyFile(from, to);
    }
  }

  static void copyFile(Path from, Path to) {
    try {
      Files.createDirectories(to.getParent());
      Files.copy(from, to, StandardCopyOption.REPLACE_EXISTING);
    } catch (IOException e) {
      log.atWarn()
          .setMessage("file copy failed")
          .addKeyValue("from", from)
          .addKeyValue("to", to)
          .addKeyValue("cause", Causes.of(e))
          .log();
    }
  }

  static void mkdirs(Path dir) {
    try {
      Files.createDirectories(dir);
    } catch (IOException e) {
      log.atWarn()
          .setMessage("directory create failed")
          .addKeyValue("path", dir)
          .addKeyValue("cause", Causes.of(e))
          .log();
    }
  }
}
