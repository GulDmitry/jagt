package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.config.source.FileVersion;
import dev.jagt.orchestrator.service.StateService.StateFile;
import dev.jagt.orchestrator.service.log.KeptRecords;
import dev.jagt.orchestrator.task.observe.Writing;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * The state file on disk: its parse cache, its atomic write and the backup every write keeps.
 * Callers hold the lock.
 */
@Slf4j
final class StateDisk {

  private final ObjectMapper mapper;
  private final Path stateFile;
  private final Path backupFile;
  private final StateParser parser;
  private final StateRecovery recovery;

  /**
   * The last parse, keyed by the file version it came from: re-parsing per accessor lets one
   * decision straddle two versions of the file. Handed out as a COPY, always — callers mutate the
   * task map in place.
   */
  private @Nullable StateFile cached;

  private @Nullable FileVersion cachedVersion;

  StateDisk(ObjectMapper mapper, Path stateFile) {
    this.mapper = mapper;
    this.stateFile = stateFile;
    backupFile = sibling(stateFile, ".bak");
    parser = new StateParser(mapper);
    recovery = new StateRecovery(parser, stateFile);
  }

  static Path sibling(Path file, String suffix) {
    return file.resolveSibling(file.getFileName() + suffix);
  }

  StateFile read() {
    if (!Files.exists(stateFile)) {
      cache(null, null);
      return new StateFile(Map.of());
    }
    FileVersion version = FileVersion.of(stateFile);
    if (cached != null && cachedVersion != null && cachedVersion.equals(version)) {
      return new StateFile(cached.tasks());
    }
    StateFile parsed;
    try {
      parsed = parser.parse(stateFile);
    } catch (IOException | JacksonException primaryFailure) {
      cache(null, null);
      return putBack(recovery.recoverFromBackup(primaryFailure));
    }
    cache(parsed, version);
    return parsed;
  }

  /**
   * A recovery has just moved the unreadable primary aside, so the next read would answer "no
   * tasks" over a backup that still holds them. Best effort: a recovery that cannot be persisted is
   * still worth returning.
   */
  private StateFile putBack(StateFile recovered) {
    if (Files.exists(stateFile)) {
      // The unreadable file could not be moved aside; writing now would copy it over the backup
      // first.
      return recovered;
    }
    try {
      write(recovered);
    } catch (UncheckedIOException | JacksonException e) {
      log.atError()
          .setMessage("state writeback failed")
          .addKeyValue("file", stateFile)
          .addKeyValue("tasks", recovered.tasks().size())
          .addKeyValue("cause", e.toString())
          .log();
    }
    return recovered;
  }

  private static @Nullable StateFile copyOf(
      @Nullable StateFile state, @Nullable FileVersion version) {
    return state == null || version == null ? null : new StateFile(state.tasks());
  }

  private void cache(@Nullable StateFile state, @Nullable FileVersion version) {
    cached = copyOf(state, version);
    cachedVersion = version;
  }

  void write(StateFile state) {
    String json = mapper.writerWithDefaultPrettyPrinter().writeValueAsString(state);
    backUpCurrentVersion();
    Writing kept = KeptRecords.write(stateFile, json.getBytes(StandardCharsets.UTF_8));
    if (kept instanceof Writing.Unwritten) {
      cache(null, null);
      kept.orThrow("Cannot write state file " + stateFile);
    }
    // Own writes never rely on the version key: two within one filesystem timestamp tick are the
    // same by it.
    cache(state, FileVersion.of(stateFile));
  }

  /**
   * Best-effort: a failed backup must not stop the write — the live file matters more than its
   * copy.
   */
  private void backUpCurrentVersion() {
    if (!Files.exists(stateFile)) {
      return;
    }
    try {
      Files.copy(stateFile, backupFile, StandardCopyOption.REPLACE_EXISTING);
    } catch (IOException e) {
      log.atWarn()
          .setMessage("state backup failed")
          .addKeyValue("from", stateFile)
          .addKeyValue("to", backupFile)
          .addKeyValue("cause", e.toString())
          .log();
    }
  }
}
