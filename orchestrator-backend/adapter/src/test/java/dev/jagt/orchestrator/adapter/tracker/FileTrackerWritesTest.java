package dev.jagt.orchestrator.adapter.tracker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigFile.TrackerConfig;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.task.ticket.TrackerWrite;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FileTrackerWritesTest {

  private static final String LIST =
      """
      - [ ] **ABC-42 — A title**
        body line
      - [x] **ABC-7 — Done one**
      - [ ] **XYZ-9 — Last**
      """;

  @TempDir private Path dir;

  private final ConfigService configService = mock(ConfigService.class);
  private final FileTrackerWrites writes = new FileTrackerWrites(configService);

  private Path file;

  @BeforeEach
  void holdTheListAndNameItsStages() throws IOException {
    file = dir.resolve("work.md");
    Files.writeString(file, LIST);
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withTracker(
                    TrackerConfig.defaults()
                        .withFile(file.toString())
                        .withStartStatus("open")
                        .withDoneStatus("done")));
  }

  @Test
  void checksTheBoxOfTheItemWhenTheTransitionIsTheDoneStatus() throws IOException {
    var written = writes.write("ABC-42", new TrackerWrite("Done", ""));

    assertThat(written.orElseThrow().facts()).contains(true);
    assertThat(Files.readString(file))
        .contains("- [x] **ABC-42 — A title**\n  body line")
        .contains("- [ ] **XYZ-9 — Last**");
  }

  @Test
  void unchecksTheBoxOfTheItemWhenTheTransitionIsTheStartStatus() throws IOException {
    writes.write("ABC-7", new TrackerWrite("open", ""));

    assertThat(Files.readString(file)).contains("- [ ] **ABC-7 — Done one**");
  }

  @Test
  void refusesTransitionTheFileHasNoStatusFor() throws IOException {
    Answer<Boolean> written = writes.write("ABC-42", new TrackerWrite("In Review", "note")).get();

    assertThat(written.facts()).isEmpty();
    assertThat(written.failure()).contains("In Review").contains("\"open\" and \"done\"");
    assertThat(Files.readString(file)).isEqualTo(LIST);
  }

  @Test
  void leavesNoTemporaryFileBesideTheList() {
    writes.write("ABC-42", new TrackerWrite("done", "note"));

    assertThat(dir.toFile().list()).containsExactly("work.md");
  }

  @Test
  void answersNothingForItemTheFileDoesNotHold() throws IOException {

    assertThat(writes.write("QQQ-1", new TrackerWrite("done", ""))).isEmpty();
    assertThat(Files.readString(file)).isEqualTo(LIST);
  }

  @Test
  void failsInsteadOfThrowingWhenTheFileIsMissing() {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withTracker(
                    TrackerConfig.defaults().withFile(dir.resolve("nothing.md").toString())));

    Answer<Boolean> written = writes.write("ABC-42", new TrackerWrite("done", "")).get();

    assertThat(written.facts()).isEmpty();
    assertThat(written.failure()).isNotBlank();
  }

  @Test
  void writesNothingForEmptyWrite() throws IOException {
    Answer<Boolean> written = writes.write("ABC-42", new TrackerWrite(" ", " ")).get();

    assertThat(written.facts()).isEmpty();
    assertThat(Files.readString(file)).isEqualTo(LIST);
  }
}
