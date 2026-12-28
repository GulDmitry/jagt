package dev.jagt.orchestrator.stand;

import dev.jagt.orchestrator.task.text.ListTail;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

final class TimelineLog {

  private final Path file;
  private final List<String> lines = new ArrayList<>();
  private Instant lastChange = StandClock.now();

  TimelineLog(Path file) {
    this.file = file;
  }

  boolean stalledFor(Duration quiet) {
    return StandClock.now().isAfter(lastChange.plus(quiet));
  }

  void note(String event) {
    append(StandClock.now().truncatedTo(ChronoUnit.SECONDS) + " stand " + event);
  }

  List<String> tail(int count) {
    return List.copyOf(ListTail.last(lines, count));
  }

  void append(String line) {
    lastChange = StandClock.now();
    lines.add(line);
    try {
      Files.writeString(file, line + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    } catch (IOException e) {
      throw new StandFailure("cannot write " + file, e);
    }
  }
}
