package dev.jagt.orchestrator.job.refine.source;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.host.layout.RecordPaths;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

class StopsSourceTest {

  private final RecordPaths records = mock(RecordPaths.class);
  private final StopsSource source = new StopsSource(new RecordLines(new JsonMapper()), records);

  @TempDir private Path folder;

  @Test
  @Tag("scenario:refine/new-stops-are-recorded")
  void collectsTheStopsAfterTheCursorWithTheirTaskAndTrigger() throws IOException {
    Path stops = folder.resolve("stops.jsonl");
    Files.writeString(
        stops,
        """
        {"at":10,"task":"ABC-41","trigger":"loop"}
        {"at":20,"task":"ABC-42","trigger":"red deploy"}
        """);
    when(records.stops()).thenReturn(stops);

    List<RefineItem> items = source.since(10);

    assertThat(items).containsExactly(new RefineItem("stops", 20, "ABC-42", "red deploy", ""));
  }
}
