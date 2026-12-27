package dev.jagt.orchestrator.job.refine;

import static dev.jagt.orchestrator.job.refine.TestRefineSettingsBuilder.refineSettings;
import static dev.jagt.orchestrator.testing.TestUnreadBuilder.unread;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import dev.jagt.orchestrator.job.refine.RefineSettings.Settings;
import dev.jagt.orchestrator.job.refine.proposal.ClassEvent;
import dev.jagt.orchestrator.job.refine.proposal.ClassEvent.Kind;
import dev.jagt.orchestrator.job.refine.proposal.ClassLedger;
import dev.jagt.orchestrator.job.refine.proposal.Clusters;
import dev.jagt.orchestrator.port.codehost.review.RequestChange;
import dev.jagt.orchestrator.port.codehost.review.RequestNotes;
import dev.jagt.orchestrator.port.codehost.review.RequestState;
import dev.jagt.orchestrator.port.host.Layout;
import dev.jagt.orchestrator.task.observe.Billed;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

class RequestSettlingWarnTest {

  private static final String REQUEST = "https://host.invalid/r/1";

  @TempDir private Path data;

  private final RequestNotes notes = mock(RequestNotes.class);
  private final FakeClock clock = new FakeClock();
  private final Settings settings = refineSettings().withProject("proj").build();
  private RequestSettling settling;

  @BeforeEach
  void proposeClassA() {
    ClassLedger ledger = new ClassLedger(new JsonMapper(), new Layout(data, null));
    settling = new RequestSettling(notes, ledger, new Clusters(clock), clock);
    ledger.record(new ClassEvent("a", Kind.PROPOSED, 1, REQUEST));
  }

  @Test
  @Tag("scenario:refine-requests/the-host-cannot-be-read")
  void warnsNamingTheClassAndTheCauseWhereTheHostCannotBeRead() {
    when(notes.change("proj", REQUEST)).thenReturn(unread().withFailure("offline").build());

    try (FakeLogCapture log = new FakeLogCapture(RequestSettling.class)) {
      settling.settle(settings);

      assertThat(log.events())
          .singleElement()
          .satisfies(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.WARN);
            assertThat(event.getKeyValuePairs())
                .extracting(pair -> pair.key + "=" + pair.value)
                .contains("key=a", "cause=offline");
          });
    }
  }

  @Test
  @Tag("scenario:refine-requests/the-notes-cannot-be-read")
  void warnsNamingTheClassAndTheCauseWhereTheNotesOfClosedRequestCannotBeRead() {
    when(notes.change("proj", REQUEST))
        .thenReturn(
            Billed.read(RequestChange.defaults().withState(RequestState.CLOSED), TokenUsage.NONE));
    when(notes.notes("proj", REQUEST)).thenReturn(unread().withFailure("offline").build());

    try (FakeLogCapture log = new FakeLogCapture(RequestSettling.class)) {
      settling.settle(settings);

      assertThat(log.events())
          .singleElement()
          .extracting(ILoggingEvent::getKeyValuePairs)
          .satisfies(pairs ->
              assertThat(pairs)
                  .extracting(pair -> pair.key + "=" + pair.value)
                  .contains("key=a", "cause=offline"));
    }
  }
}
