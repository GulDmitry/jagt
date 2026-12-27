package dev.jagt.orchestrator.service.assistant;

import static dev.jagt.orchestrator.service.TestOrchestratorPathsBuilder.orchestratorPaths;
import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.spi.ILoggingEvent;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.task.ticket.TicketCopy;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class KeptTicketTextsTest {

  @TempDir private Path root;

  @Test
  void forgetsTheReadOfTaskSoItsTicketIsReadAgain() {
    KeptTicketTexts kept = new KeptTicketTexts(orchestratorPaths().withRoot(root).build());
    kept.markRead("ABC-42", 1_000L);

    kept.forget("ABC-42");

    assertThat(kept.readSince("ABC-42", 0L)).isFalse();
  }

  @Test
  void readsTicketAgainWhenItsKeptTextPredatesNewStint() throws IOException {
    KeptTicketTexts kept = new KeptTicketTexts(orchestratorPaths().withRoot(root).build());
    kept.keep("ABC-42", new TicketCopy("Widget layout is off", ""));
    Files.setLastModifiedTime(
        orchestratorPaths().withRoot(root).build().ticketText("ABC-42"),
        FileTime.fromMillis(1_000L));

    assertThat(kept.readSince("ABC-42", 2_000L)).isFalse();
  }

  @Test
  void readsNoTicketAgainWhenItsKeptTextWasReadInsideStint() throws IOException {
    KeptTicketTexts kept = new KeptTicketTexts(orchestratorPaths().withRoot(root).build());
    kept.keep("ABC-42", new TicketCopy("Widget layout is off", ""));
    Files.setLastModifiedTime(
        orchestratorPaths().withRoot(root).build().ticketText("ABC-42"),
        FileTime.fromMillis(3_000L));

    assertThat(kept.readSince("ABC-42", 2_000L)).isTrue();
  }

  @Test
  void keepsNoFingerprintWhereTheTextCannotBeWritten() throws IOException {
    OrchestratorPaths paths = orchestratorPaths().withRoot(root).build();
    Files.createDirectories(paths.ticketText("ABC-42"));
    KeptTicketTexts kept = new KeptTicketTexts(paths);

    try (FakeLogCapture log = new FakeLogCapture(KeptTicketTexts.class)) {
      kept.keep("ABC-42", new TicketCopy("Widget layout is off", "f1"));

      assertThat(log.events())
          .extracting(ILoggingEvent::getFormattedMessage)
          .containsExactly("ticket text keep failed");
    }
    assertThat(paths.ticketText("ABC-42").resolveSibling("ticket-text.fingerprint")).doesNotExist();
  }

  @Test
  void warnsWhereTheFingerprintCannotBeWritten() throws IOException {
    OrchestratorPaths paths = orchestratorPaths().withRoot(root).build();
    Files.createDirectories(paths.ticketText("ABC-42").resolveSibling("ticket-text.fingerprint"));
    KeptTicketTexts kept = new KeptTicketTexts(paths);

    try (FakeLogCapture log = new FakeLogCapture(KeptTicketTexts.class)) {
      kept.keep("ABC-42", new TicketCopy("Widget layout is off", "f1"));

      assertThat(log.events())
          .extracting(ILoggingEvent::getFormattedMessage)
          .containsExactly("ticket text keep failed");
    }
  }

  @Test
  void forgetsKeptTextFromDisk() {
    KeptTicketTexts kept = new KeptTicketTexts(orchestratorPaths().withRoot(root).build());
    kept.keep("ABC-42", new TicketCopy("Widget layout is off", ""));

    kept.forget("ABC-42");

    assertThat(kept.of("ABC-42")).isEmpty();
  }
}
