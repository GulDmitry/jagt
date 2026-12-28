package dev.jagt.orchestrator.job.refine.source;

import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.port.host.layout.RecordPaths;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/** The red check rounds on a task's head, as the moves record in {@code moves.jsonl} holds them. */
@Component
@RequiredArgsConstructor
class RedChecksSource implements RefineSource {

  private static final String READ = "ChecksRead";
  private static final String RED = "red on head";

  private final RecordLines lines;
  private final RecordPaths records;

  @Override
  public String id() {
    return "red-checks";
  }

  @Override
  public List<RefineItem> since(long cursor) {
    return lines.since(records.moves(), cursor, this::red);
  }

  private Optional<RefineItem> red(JsonNode line) {
    JsonNode move = line.path("move");
    boolean redOnHead =
        READ.equals(move.path("type").asString(""))
            && move.path("onHead").asBoolean(false)
            && isRed(move.path("hostStatus").asString(""));
    return redOnHead
        ? Optional.of(
            new RefineItem(
                id(),
                line.path("at").asLong(0),
                line.path("alias").asString(""),
                subject(move.path("failing")),
                move.path("tip").asString("")))
        : Optional.empty();
  }

  private static boolean isRed(String hostStatus) {
    return Pipeline.RED.name().equals(hostStatus) || Pipeline.of(hostStatus) == Pipeline.RED;
  }

  private static String subject(JsonNode failing) {
    String names =
        failing.values().stream()
            .map(job -> job.path("value").asString(""))
            .collect(Collectors.joining(", "));
    return names.isBlank() ? RED : names + " " + RED;
  }
}
