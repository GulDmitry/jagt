package dev.jagt.orchestrator.job.fault;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

public final class FaultSchedules {

  public List<FaultCase> cases() {
    return rows("/fault-schedules.txt")
        .map(cells -> new FaultCase(cells[0], Long.parseLong(cells[1]), events(cells[2]), cells[3]))
        .toList();
  }

  public List<FaultEnding> allowed() {
    return rows("/fault-endings.txt")
        .map(cells -> new FaultEnding(events(cells[0]), cells[1], cells[2]))
        .toList();
  }

  private Stream<String[]> rows(String resource) {
    try (InputStream in =
        Objects.requireNonNull(FaultSchedules.class.getResourceAsStream(resource))) {
      return new String(in.readAllBytes(), StandardCharsets.UTF_8)
              .lines()
              .filter(line -> !line.isBlank() && !line.startsWith("#"))
              .map(line -> Stream.of(line.split("\\|")).map(String::strip).toArray(String[]::new))
              .toList()
              .stream();
    } catch (IOException e) {
      throw new UncheckedIOException("cannot read " + resource, e);
    }
  }

  private List<FaultEvent> events(String spelled) {
    return Stream.of(spelled.split(",")).map(FaultEvent::named).toList();
  }
}
