package dev.jagt.orchestrator.job.refine.source;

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
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Reads a JSON-lines record file into the items its lines say, those after a cursor. */
@Component
@RequiredArgsConstructor
public class RecordLines {

  private final ObjectMapper mapper;

  List<RefineItem> since(Path file, long since, Function<JsonNode, Optional<RefineItem>> item) {
    if (!Files.isRegularFile(file)) {
      return List.of();
    }
    List<RefineItem> items = new ArrayList<>();
    try {
      for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
        if (!line.isBlank()) {
          item.apply(mapper.readTree(line)).filter(read -> read.at() > since).ifPresent(items::add);
        }
      }
    } catch (IOException | JacksonException | DateTimeException unread) {
      throw new SourceUnreadable(file, unread);
    }
    items.sort(Comparator.comparingLong(RefineItem::at));
    return items;
  }
}
