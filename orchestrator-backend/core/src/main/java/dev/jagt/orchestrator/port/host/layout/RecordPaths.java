package dev.jagt.orchestrator.port.host.layout;

import dev.jagt.orchestrator.port.host.Layout;
import java.nio.file.Path;
import lombok.RequiredArgsConstructor;

/** The append-only record files under the data folder. */
@RequiredArgsConstructor
public class RecordPaths {

  private final Layout layout;

  public Path records() {
    return layout.data().resolve(Layout.RECORDS);
  }

  public Path usageByDay() {
    return record("usage-by-day.jsonl");
  }

  public Path finished() {
    return record("finished.jsonl");
  }

  public Path misses() {
    return record("misses.jsonl");
  }

  public Path interactions() {
    return record("interactions.jsonl");
  }

  public Path stops() {
    return record("stops.jsonl");
  }

  public Path stuck() {
    return record("stuck.jsonl");
  }

  public Path stopsReviewed() {
    return record("stops-reviewed.jsonl");
  }

  public Path moves() {
    return record("moves.jsonl");
  }

  public Path record(String name) {
    return records().resolve(name);
  }
}
