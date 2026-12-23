package dev.jagt.orchestrator.job.codereview.request;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/** One request's file of entries, a line each: read whole, appended to, moved aside if unparsed. */
@Slf4j
final class LedgerFile {

  static final JsonMapper MAPPER = new JsonMapper();

  private LedgerFile() {}

  static List<LedgerEntry> read(Path file) {
    try {
      List<LedgerEntry> entries = new ArrayList<>();
      for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
        if (!line.isBlank()) {
          entries.add(MAPPER.readValue(line, LedgerEntry.class));
        }
      }
      return entries;
    } catch (IOException unreadable) {
      throw new UncheckedIOException("cannot read " + file, unreadable);
    } catch (JacksonException unparsed) {
      aside(file, unparsed);
      return List.of();
    }
  }

  static void append(Path file, List<LedgerEntry> lines) {
    StringBuilder text = new StringBuilder();
    for (LedgerEntry line : lines) {
      text.append(MAPPER.writeValueAsString(line)).append('\n');
    }
    try {
      Files.createDirectories(file.getParent());
      Files.writeString(
          file, text, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    } catch (IOException unwritten) {
      throw new UncheckedIOException("cannot append to " + file, unwritten);
    }
  }

  static void aside(Path file, JacksonException unparsed) {
    Path corrupt = file.resolveSibling(file.getFileName() + ".corrupt");
    try {
      Files.move(file, corrupt, StandardCopyOption.REPLACE_EXISTING);
    } catch (IOException unmoved) {
      throw new UncheckedIOException("cannot move aside " + file, unmoved);
    }
    log.atWarn()
        .setMessage("code review ledger unreadable")
        .addKeyValue("file", file)
        .addKeyValue("cause", unparsed.getOriginalMessage())
        .addKeyValue("effect", "it moved aside and the request starts empty")
        .log();
  }
}
