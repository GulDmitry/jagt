package dev.jagt.orchestrator.adapter.assistant;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.extern.slf4j.Slf4j;

/** The size of each tool result a fenced run received, one number a line, appended by its hook. */
@Slf4j
record ResultSizes(Path file) {

  int total() {
    if (!Files.exists(file)) {
      return 0;
    }
    try {
      return Files.readAllLines(file).stream()
          .map(String::strip)
          .filter(line -> !line.isEmpty())
          .mapToInt(Integer::parseInt)
          .sum();
    } catch (IOException | NumberFormatException e) {
      log.atWarn()
          .setMessage("result sizes unreadable")
          .addKeyValue("file", file)
          .addKeyValue("cause", e.toString())
          .addKeyValue("effect", "no tool result counted")
          .log();
      return 0;
    }
  }

  void discard() {
    try {
      Files.deleteIfExists(file);
    } catch (IOException e) {
      log.atWarn()
          .setMessage("result sizes kept")
          .addKeyValue("file", file)
          .addKeyValue("cause", e.toString())
          .addKeyValue("effect", "file left in the temporary folder")
          .log();
    }
  }
}
