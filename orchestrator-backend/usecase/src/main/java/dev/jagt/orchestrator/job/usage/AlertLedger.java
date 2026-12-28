package dev.jagt.orchestrator.job.usage;

import dev.jagt.orchestrator.service.log.KeptRecords;
import dev.jagt.orchestrator.task.observe.Writing;
import java.io.IOException;
import java.io.Reader;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import lombok.extern.slf4j.Slf4j;

@Slf4j
class AlertLedger {

  private final Path file;

  AlertLedger(Path file) {
    this.file = file;
  }

  Map<String, String> kept() {
    Properties read = new Properties();
    try (Reader in = Files.newBufferedReader(file)) {
      read.load(in);
    } catch (NoSuchFileException _) {
      return Map.of();
    } catch (IOException | IllegalArgumentException e) {
      log.atWarn()
          .setMessage("usage alerts unread")
          .addKeyValue("file", file)
          .addKeyValue("cause", e.toString())
          .addKeyValue("effect", "the levels already told are told again")
          .log();
      return Map.of();
    }
    Map<String, String> told = new HashMap<>();
    read.forEach((key, period) -> told.put(key.toString(), period.toString()));
    return told;
  }

  Writing keep(Map<String, String> firedIn) {
    Properties write = new Properties();
    write.putAll(firedIn);
    Writing kept;
    try {
      StringWriter out = new StringWriter();
      write.store(out, null);
      kept = KeptRecords.write(file, out.toString());
    } catch (IOException unwritable) {
      kept = new Writing.Unwritten(unwritable.toString());
    }
    if (kept instanceof Writing.Unwritten unwritten) {
      log.atWarn()
          .setMessage("usage alerts not kept")
          .addKeyValue("file", file)
          .addKeyValue("cause", unwritten.cause())
          .addKeyValue("effect", "a restart tells them again")
          .log();
    }
    return kept;
  }
}
