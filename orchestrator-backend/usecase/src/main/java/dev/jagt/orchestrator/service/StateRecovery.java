package dev.jagt.orchestrator.service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;

/** Answers a read whose primary state file is unreadable, from the backup beside it. */
@Slf4j
final class StateRecovery {

  private final StateParser parser;
  private final Path stateFile;
  private final Path backupFile;
  private final Path corruptFile;

  StateRecovery(StateParser parser, Path stateFile) {
    this.parser = parser;
    this.stateFile = stateFile;
    backupFile = StateDisk.sibling(stateFile, ".bak");
    corruptFile = StateDisk.sibling(stateFile, ".corrupt");
  }

  /**
   * The primary is unreadable: fall back to the backup and keep the bad file for inspection, but
   * only when the backup actually parses. With nothing to fall back to, FAILING is the safe
   * outcome.
   */
  StateService.StateFile recoverFromBackup(Exception primaryFailure) {
    if (Files.exists(backupFile)) {
      try {
        StateService.StateFile recovered = parser.parse(backupFile);
        log.atError()
            .setMessage("state file unreadable")
            .addKeyValue("file", stateFile)
            .addKeyValue("cause", primaryFailure.toString())
            .addKeyValue("tasks", recovered.tasks().size())
            .addKeyValue("from", backupFile)
            .addKeyValue("kept", corruptFile)
            .log();
        setAsideCorruptFile();
        return recovered;
      } catch (IOException | JacksonException backupFailure) {
        log.atError()
            .setMessage("state backup unreadable")
            .addKeyValue("file", backupFile)
            .addKeyValue("cause", backupFailure.toString())
            .log();
      }
    }
    throw new UncheckedIOException(
        "Cannot read state file "
            + stateFile
            + " and no usable backup at "
            + backupFile
            + " — fix or remove the file; jagt will not start with an empty task list over"
            + " an existing state file",
        asIoException(primaryFailure));
  }

  private void setAsideCorruptFile() {
    try {
      Files.move(stateFile, corruptFile, StandardCopyOption.REPLACE_EXISTING);
    } catch (IOException e) {
      log.atWarn()
          .setMessage("state file move aside failed")
          .addKeyValue("from", stateFile)
          .addKeyValue("to", corruptFile)
          .addKeyValue("cause", e.toString())
          .log();
    }
  }

  private static IOException asIoException(Exception e) {
    return e instanceof IOException io ? io : new IOException(e);
  }
}
