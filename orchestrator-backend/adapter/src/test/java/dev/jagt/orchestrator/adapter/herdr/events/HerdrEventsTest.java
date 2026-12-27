package dev.jagt.orchestrator.adapter.herdr.events;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.adapter.herdr.FakeHerdrWire;
import dev.jagt.orchestrator.adapter.herdr.HerdrApi;
import dev.jagt.orchestrator.adapter.herdr.HerdrHome;
import dev.jagt.orchestrator.adapter.herdr.HerdrProperties;
import dev.jagt.orchestrator.job.reconcile.ReconcileOnWindowEnd;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.testing.FakeHost;
import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.ObjectProvider;

class HerdrEventsTest {

  private final ReconcileOnWindowEnd reconcile = mock(ReconcileOnWindowEnd.class);
  private final FakeHerdrWire herdr;
  private final HerdrEvents events;

  @SuppressWarnings("unchecked")
  HerdrEventsTest() throws IOException {
    herdr = new FakeHerdrWire();
    ObjectProvider<ReconcileOnWindowEnd> provider = mock(ObjectProvider.class);
    when(provider.getObject()).thenReturn(reconcile);
    events =
        new HerdrEvents(
            new HerdrApi(
                new HerdrHome(
                    FakeHost.machine(), new HerdrProperties("/bin/herdr", "/state/herdr")),
                mock(Processes.class),
                herdr),
            provider);
  }

  @ParameterizedTest
  @ValueSource(strings = {"pane_exited", "pane_closed"})
  @Tag("scenario:session-host/a-herdr-pane-exits-or-closes")
  void runsTheReconcileJobAtOnceWherePaneEventArrives(String event) {
    herdr.getLayout().withTab("ABC-1", true);
    herdr
        .getLayout()
        .getPushed()
        .add("{\"data\":{\"pane_id\":\"w1:p1\"},\"event\":\"" + event + "\"}");

    events.listen("jagt");

    verify(reconcile).windowEnded("jagt");
  }

  @Test
  @Tag("scenario:session-host/the-event-stream-is-lost")
  void reportsTheSubscriptionHeldWhereTheServerListens() {
    herdr.getLayout().withTab("ABC-1", true);

    boolean held = events.listen("jagt");

    assertThat(held).isTrue();
  }

  @Test
  @Tag("scenario:session-host/the-event-stream-is-lost")
  void reportsNoSubscriptionWhereNoServerListens() {
    herdr.down();

    boolean held = events.listen("jagt");

    assertThat(held).isFalse();
  }

  @Test
  @Tag("scenario:session-host/a-herdr-pane-exits-or-closes")
  void runsNothingWhereNoPaneEnds() {
    herdr.getLayout().withTab("ABC-1", true);

    events.listen("jagt");

    verify(reconcile, never()).windowEnded("jagt");
  }

  @Test
  @Tag("scenario:session-host/the-event-stream-is-lost")
  void reconcilesWithOneSnapshotAndRunsTheReconcileJobForTheWindowThatEndedWhileLost() {
    herdr.getLayout().withTab("ABC-1", true);
    herdr
        .getLayout()
        .getPushed()
        .add("{\"id\":\"jagt\",\"error\":{\"code\":\"events_lost\",\"message\":\"events lost\"}}");
    events.listen("jagt");
    herdr.getLayout().getPanes().clear();

    events.listen("jagt");

    verify(reconcile, times(1)).windowEnded("jagt");
  }

  @Test
  @Tag("scenario:session-host/the-event-stream-is-lost")
  void runsTheReconcileJobWhereOnePaneOfTwoIsMissingFromTheNextSnapshot() {
    herdr.getLayout().withTab("ABC-1", true).withTab("ABC-2", true);
    events.listen("jagt");
    herdr.getLayout().getPanes().remove("w1:p1");

    events.listen("jagt");

    verify(reconcile, times(1)).windowEnded("jagt");
  }

  @Test
  @Tag("scenario:session-host/the-event-stream-is-lost")
  void stopsReadingTheConnectionWhereEventsWereLost() {
    herdr.getLayout().withTab("ABC-1", true);
    herdr
        .getLayout()
        .getPushed()
        .addAll(
            List.of(
                "{\"id\":\"jagt\",\"error\":{\"code\":\"events_lost\",\"message\":\"lost\"}}",
                "{\"data\":{\"pane_id\":\"w1:p1\"},\"event\":\"pane_exited\"}"));

    events.listen("jagt");

    verify(reconcile, never()).windowEnded("jagt");
  }
}
