package dev.jagt.orchestrator.job.refine.source;

import dev.jagt.orchestrator.port.host.layout.RecordPaths;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The stops jagt put on tasks, as {@code stops.jsonl} records them. */
@Component
@RequiredArgsConstructor
public class StopsSource implements RefineSource {

  private final RecordLines lines;
  private final RecordPaths records;

  @Override
  public String id() {
    return "stops";
  }

  @Override
  public List<RefineItem> since(long cursor) {
    return lines.since(
        records.stops(),
        cursor,
        line ->
            Optional.of(
                new RefineItem(
                    id(),
                    line.path("at").asLong(0),
                    line.path("task").asString(""),
                    line.path("trigger").asString(""),
                    "")));
  }
}
