package dev.jagt.orchestrator.adapter.tracker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.assistant.TrackerAssistant;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigFile.TrackerConfig;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.task.observe.Billed;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.ticket.TicketCopy;
import dev.jagt.orchestrator.task.ticket.TicketFacts;
import dev.jagt.orchestrator.task.ticket.TrackerWrite;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class FileTrackerAssistantTest {

  private static final String LIST =
      """
      # Work

      - [ ] **ABC-42 — A title**
        first body line

        second body line
      - [x] **ABC-7 — Done one**
      - [ ] a line without a key
        stray text
      - [ ] **XYZ-9 — Last**
      ## Later
      - [ ] **ABC-8 — Under a heading**
      """;

  @TempDir private Path dir;

  private final TrackerAssistant elsewhere = mock(TrackerAssistant.class);
  private final ConfigService configService = mock(ConfigService.class);
  private final FileTrackerAssistant assistant =
      new FileTrackerAssistant(elsewhere, configService, new FileTrackerWrites(configService));

  private Path file;

  @BeforeEach
  void holdTheList() throws IOException {
    file = dir.resolve("work.md");
    Files.writeString(file, LIST);
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults().withTracker(TrackerConfig.defaults().withFile(file.toString())));
  }

  @Nested
  class ItemReading {
    @Test
    void readsAnUncheckedItemAsOpenWithFileLink() throws IOException {
      TicketFacts facts = assistant.readTicket("ABC-42").facts().orElseThrow();

      assertThat(facts.key()).isEqualTo("ABC-42");
      assertThat(facts.title()).isEqualTo("A title");
      assertThat(facts.trackerStatus()).isEqualTo("open");
      assertThat(facts.url()).isEqualTo("file://" + file + "#ABC-42");
      assertThat(facts.usable()).isTrue();
    }

    @Test
    void readsCheckedItemAsDone() throws IOException {
      assertThat(assistant.readTicket("ABC-7").facts().orElseThrow().trackerStatus())
          .isEqualTo("done");
    }

    @Test
    void readsTheTitleAndBodyVerbatimUpToTheNextItem() throws IOException {
      assertThat(assistant.readTicketText("ABC-42").facts().map(TicketCopy::text))
          .contains("A title\n  first body line\n\n  second body line");
    }

    @Test
    void fingerprintsTheSameItemAlikeAndAnotherItemApart() throws IOException {
      var first = assistant.readTicketText("XYZ-9").facts().orElseThrow().fingerprint();
      var again = assistant.readTicketText("XYZ-9").facts().orElseThrow().fingerprint();
      var other = assistant.readTicketText("ABC-42").facts().orElseThrow().fingerprint();

      assertThat(first).isNotEmpty().isEqualTo(again).isNotEqualTo(other);
    }

    @Test
    void endsBodyAtHeading() throws IOException {
      var text = assistant.readTicketText("XYZ-9").facts().map(TicketCopy::text);

      assertThat(text).contains("Last");
    }

    @Test
    void doesNotTakeLineWithoutKeyForAnItem() throws IOException {
      assertThat(assistant.findCandidates("").facts().orElseThrow())
          .doesNotContain("a line without a key");
    }
  }

  @Nested
  class DelegateQueries {
    @Test
    void asksTheDelegateAboutKeyTheFileDoesNotHold() throws IOException {
      Billed<TicketFacts> other = Billed.unreadable();
      when(elsewhere.readTicket("QQQ-1", List.of())).thenReturn(other);

      assertThat(assistant.readTicket("QQQ-1")).isSameAs(other);
    }

    @Test
    void asksTheDelegateAboutUrlWithoutOpeningTheFile() {
      Billed<TicketFacts> other = Billed.unreadable();
      when(elsewhere.readTicket("https://tracker/ABC-42", List.of())).thenReturn(other);

      assertThat(assistant.readTicket("https://tracker/ABC-42")).isSameAs(other);
      verifyNoInteractions(configService);
    }

    @Test
    @Tag("scenario:unattended-work/an-item-s-own-link")
    void answersTheItemsOwnLinkFromTheFileWithoutTheDelegate() {
      var text =
          assistant.readTicketText("file://" + file + "#XYZ-9").facts().map(TicketCopy::text);

      assertThat(text).contains("Last");
      verifyNoInteractions(elsewhere);
    }

    @Test
    void asksTheDelegateAboutTheLinkOfAnotherFile() {
      String other = "file://" + dir.resolve("other.md") + "#XYZ-9";
      when(elsewhere.readTicketText(other))
          .thenReturn(Billed.read(new TicketCopy("elsewhere", ""), TokenUsage.NONE));

      assertThat(assistant.readTicketText(other).facts().map(TicketCopy::text))
          .contains("elsewhere");
    }

    @Test
    void asksTheDelegateForTheTextOfKeyTheFileDoesNotHold() throws IOException {
      when(elsewhere.readTicketText("QQQ-1"))
          .thenReturn(Billed.read(new TicketCopy("elsewhere", ""), TokenUsage.NONE));

      assistant.readTicketText("QQQ-1");

      verify(elsewhere).readTicketText("QQQ-1");
    }
  }

  @Nested
  class WriteDelegation {
    @ParameterizedTest
    @ValueSource(strings = {"QQQ-1", "https://tracker/ABC-42"})
    void asksTheDelegateToWriteItemTheFileDoesNotHold(String ref) {
      TrackerWrite write = new TrackerWrite("done", "");
      Answer<Boolean> other = Answer.unavailable();
      when(elsewhere.write(ref, write)).thenReturn(other);

      assertThat(assistant.write(ref, write)).isSameAs(other);
    }

    @Test
    void writesItemTheFileHoldsWithoutAskingTheDelegate() throws IOException {
      assistant.write("ABC-42", new TrackerWrite("", "note"));

      assertThat(Files.readString(file)).contains("  > note");
      verifyNoInteractions(elsewhere);
    }
  }

  @Nested
  class FileListing {
    @Test
    void listsEveryKeyInFileOrder() throws IOException {
      assertThat(assistant.findCandidates("").facts())
          .contains(List.of("ABC-42", "ABC-7", "XYZ-9", "ABC-8"));
    }

    @Test
    void costsNothingToRead() throws IOException {
      assertThat(assistant.readTicket("ABC-42").usage()).isEqualTo(TokenUsage.NONE);
    }

    @Test
    void isUnavailableRatherThanEmptyWhenTheFileIsMissing() {
      when(configService.load())
          .thenReturn(
              ConfigFile.defaults()
                  .withTracker(
                      TrackerConfig.defaults().withFile(dir.resolve("nothing.md").toString())));

      Reading<?> unreadable = new Reading.Unreadable<>(Observation.Cause.FAILED);

      assertThat(assistant.findCandidates("").reading()).isEqualTo(unreadable);
      assertThat(assistant.readTicket("ABC-42").facts()).isEmpty();
      assertThat(assistant.readTicketText("ABC-42").reading()).isEqualTo(unreadable);
    }

    @Test
    void answersAnEmptyListWhenTheFileHoldsNoItem() throws IOException {
      Files.writeString(file, "# Nothing here\n");

      assertThat(assistant.findCandidates("").facts()).contains(List.of());
    }
  }
}
