package dev.jagt.orchestrator.job.refine.source;

import dev.jagt.orchestrator.service.Causes;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DateTimeException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Reads a JSON-lines record file into the items its lines say, those after a cursor. */
@Component
@RequiredArgsConstructor
@Slf4j
public class RecordLines {

  private final ObjectMapper mapper;

  List<RefineItem> since(Path file, long since, Function<JsonNode, Optional<RefineItem>> item) {
    if (!Files.isRegularFile(file)) {
      return List.of();
    }
    List<String> lines;
    try {
      lines = Files.readAllLines(file, StandardCharsets.UTF_8);
    } catch (IOException unread) {
      throw new SourceUnreadable(file, unread);
    }
    List<RefineItem> items = new ArrayList<>();
    int skipped = 0;
    String cause = "";
    for (String line : lines) {
      if (line.isBlank()) {
        continue;
      }
      try {
        item.apply(mapper.readTree(line)).filter(read -> read.at() > since).ifPresent(items::add);
      } catch (JacksonException | DateTimeException malformed) {
        skipped++;
        cause = Causes.of(malformed);
        log.atDebug()
            .setMessage("record line skipped")
            .addKeyValue("file", file)
            .addKeyValue("cause", cause)
            .log();
      }
    }
    if (skipped > 0) {
      log.atWarn()
          .setMessage("record lines skipped")
          .addKeyValue("file", file)
          .addKeyValue("value", skipped)
          .addKeyValue("cause", cause)
          .addKeyValue("effect", "the other lines are read")
          .log();
    }
    items.sort(Comparator.comparingLong(RefineItem::at));
    return items;
  }
}
