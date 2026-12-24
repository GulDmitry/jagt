package dev.jagt.orchestrator.adapter.tracker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigFile.TrackerConfig;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.task.ticket.TrackerWrite;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FileTrackerWritesCommentTest {

  @TempDir private Path dir;

  private final ConfigService configService = mock(ConfigService.class);
  private final FileTrackerWrites writes = new FileTrackerWrites(configService);

  @Test
  void appendsTheCommentAsQuotedLineAtTheEndOfTheItemBody() throws IOException {
    Path file = dir.resolve("work.md");
    Files.writeString(file, "- [ ] **ABC-1 — T**\n  body\n- [x] **ABC-2 — U**\n");
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults().withTracker(TrackerConfig.defaults().withFile(file.toString())));

    writes.write("ABC-1", new TrackerWrite("", "Request opened"));

    assertThat(Files.readString(file))
        .isEqualTo("- [ ] **ABC-1 — T**\n  body\n  > Request opened\n- [x] **ABC-2 — U**\n");
  }

  @Test
  void quotesEveryLineOfCommentSpanningLines() throws IOException {
    Path file = dir.resolve("work.md");
    Files.writeString(file, "- [ ] **ABC-1 — T**\n- [x] **ABC-2 — U**\n");
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults().withTracker(TrackerConfig.defaults().withFile(file.toString())));

    writes.write("ABC-1", new TrackerWrite("", "one\n# two"));

    assertThat(Files.readString(file))
        .isEqualTo("- [ ] **ABC-1 — T**\n  > one\n  > # two\n- [x] **ABC-2 — U**\n");
  }

  @Test
  void appendsTheCommentBeforeTheBlankLinesThatEndTheItem() throws IOException {
    Path file = dir.resolve("work.md");
    Files.writeString(file, "- [ ] **ABC-1 — T**\n  body\n\n- [ ] **ABC-2 — U**\n");
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults().withTracker(TrackerConfig.defaults().withFile(file.toString())));

    writes.write("ABC-1", new TrackerWrite("", "note"));

    assertThat(Files.readString(file))
        .isEqualTo("- [ ] **ABC-1 — T**\n  body\n  > note\n\n- [ ] **ABC-2 — U**\n");
  }
}
