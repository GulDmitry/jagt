package dev.jagt.orchestrator.job.refine;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.job.refine.RefineCursors.Cursors;
import dev.jagt.orchestrator.port.host.Layout;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

class RefineCursorsTest {

  @TempDir private Path data;

  private RefineCursors cursors;

  @BeforeEach
  void openCursors() {
    cursors = new RefineCursors(new JsonMapper(), new Layout(data, null));
  }

  @Test
  void startsAtZeroWithoutFile() {
    assertThat(cursors.load()).isEqualTo(new Cursors(0, Map.of()));
  }

  @Test
  void savedCursorIsReadBack() {
    cursors.save(new Cursors(7, Map.of("stops", 5L)));

    assertThat(cursors.load()).isEqualTo(new Cursors(7, Map.of("stops", 5L)));
  }

  @Test
  void fileThatIsNotJsonStartsAtZero() throws IOException {
    Files.createDirectories(data.resolve("refine"));
    Files.writeString(data.resolve("refine/cursors.json"), "{ not json");

    assertThat(cursors.load()).isEqualTo(new Cursors(0, Map.of()));
  }
}
