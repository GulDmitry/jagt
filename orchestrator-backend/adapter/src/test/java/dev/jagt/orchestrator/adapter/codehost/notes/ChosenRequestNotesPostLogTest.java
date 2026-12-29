package dev.jagt.orchestrator.adapter.codehost.notes;

import static dev.jagt.orchestrator.adapter.codehost.TestShopProjectBuilder.shopProject;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import dev.jagt.orchestrator.adapter.codehost.notes.gitlab.GitLabNotes;
import dev.jagt.orchestrator.port.codehost.review.NoteAnchor;
import dev.jagt.orchestrator.port.codehost.review.NoteDraft;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.testing.FakeHost;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ChosenRequestNotesPostLogTest {

  private static final String REQUEST = "https://git.corp.invalid/acme/shop/-/merge_requests/7";

  private final Processes processes = mock(Processes.class);
  private final ConfigService configService = mock(ConfigService.class);
  private final ChosenRequestNotes notes =
      new ChosenRequestNotes(
          configService,
          List.of(new GitLabNotes(processes, new ReachLedger(), FakeHost.machine())),
          new UnlistedBots(configService));

  @BeforeEach
  void shopIsOnGitLab() {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(Map.of("shop", shopProject().withKind("gitlab").build())));
  }

  @Test
  void twoPostsOfOneTextLogTwinHashesAndNeverTheText() {
    when(processes.run(isNull(), any(Duration.class), anyList()))
        .thenReturn(new Processes.Result(0, "{\"id\":99}", ""));
    NoteDraft draft = new NoteDraft("secret wording", "", NoteAnchor.NONE);

    try (FakeLogCapture log = new FakeLogCapture(ChosenRequestNotes.class)) {
      notes.post("shop", REQUEST, draft);
      notes.post("shop", REQUEST, draft);

      assertThat(log.events())
          .extracting(ILoggingEvent::getLevel, ILoggingEvent::getMessage)
          .containsExactly(
              tuple(Level.INFO, "request note posted"), tuple(Level.INFO, "request note posted"));
      assertThat(log.events())
          .flatExtracting(ILoggingEvent::getKeyValuePairs)
          .extracting(pair -> pair.key + "=" + pair.value)
          .contains("project=shop", "url=" + REQUEST, "replyTo=", "note=99", "chars=14")
          .noneMatch(pair -> pair.contains("secret"));
      assertThat(log.events().get(0).getKeyValuePairs().getLast().value)
          .isEqualTo(log.events().get(1).getKeyValuePairs().getLast().value);
    }
  }

  @Test
  void refusedPostWarnsWithItsCauseAndEffect() {
    when(processes.run(isNull(), any(Duration.class), anyList()))
        .thenReturn(new Processes.Result(1, "", "HTTP 403 forbidden"));

    try (FakeLogCapture log = new FakeLogCapture(ChosenRequestNotes.class)) {
      notes.post("shop", REQUEST, new NoteDraft("secret wording", "", NoteAnchor.NONE));

      assertThat(log.events())
          .singleElement()
          .satisfies(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.WARN);
            assertThat(event.getMessage()).isEqualTo("request note post failed");
            assertThat(event.getKeyValuePairs())
                .extracting(pair -> pair.key + "=" + pair.value)
                .contains("project=shop", "url=" + REQUEST, "effect=the note is not posted")
                .anyMatch(pair -> pair.startsWith("cause="))
                .noneMatch(pair -> pair.contains("secret"));
          });
    }
  }
}
