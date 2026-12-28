package dev.jagt.orchestrator.adapter.herdr;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.adapter.FakeSink;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.terminal.WindowStream;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.testing.FakeHost;
import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class HerdrWindowStreamTest {

  private static final Duration WAIT_CEILING = Duration.ofMinutes(5);

  private final FakeHerdrWire herdr = new FakeHerdrWire();
  private final HerdrApi api =
      new HerdrApi(
          new HerdrHome(FakeHost.machine(), new HerdrProperties("/bin/herdr", "/state/herdr")),
          mock(Processes.class),
          herdr);
  private final HerdrWindowStream stream =
      new HerdrWindowStream(api, new HerdrReads(api, new HerdrListing(api), mock(Clock.class)));

  HerdrWindowStreamTest() throws IOException {}

  @Test
  void deliversTheScreenAsItIsWhenTheViewOpens() throws Exception {
    herdr.getLayout().withTab("ABC-1", true).showing("ABC-1", "hello");
    FakeSink sink = new FakeSink();

    var view = (Reading.Read<WindowStream.WindowView>) stream.open("jagt", "ABC-1", 80, 24, sink);

    assertThat(sink.next()).endsWith("hello");
    view.value().close();
  }

  @Test
  void redrawsTheScreenOnceItChanges() throws Exception {
    herdr.getLayout().withTab("ABC-1", true).showing("ABC-1", "first");
    FakeSink sink = new FakeSink();
    var opened = (Reading.Read<WindowStream.WindowView>) stream.open("jagt", "ABC-1", 80, 24, sink);
    try (var _ = opened.value()) {
      sink.next();
      herdr.getLayout().showing("ABC-1", "second");

      assertThat(sink.next()).endsWith("second");
    }
  }

  @Test
  void typesIntoTheWindowAsHumansDo() throws Exception {
    herdr.getLayout().withTab("ABC-1", true);
    var opened =
        (Reading.Read<WindowStream.WindowView>)
            stream.open("jagt", "ABC-1", 80, 24, new FakeSink());
    try (var view = opened.value()) {

      view.type("ls");
    }

    assertThat(herdr.getLayout().screenOf("ABC-1")).endsWith("ls");
  }

  @Test
  void endsTheViewNamingWhyWhereTheScreenCannotBeRead() {
    herdr.getLayout().withTab("ABC-1", true);
    herdr.refusing("pane.read", "pane_not_found");
    FakeSink sink = new FakeSink();

    stream.open("jagt", "ABC-1", 80, 24, sink);

    await().atMost(WAIT_CEILING).until(() -> sink.endedWith() != null);
    assertThat(sink.endedWith()).contains("pane_not_found");
  }

  @Test
  void redrawsLineFeedsAsCarriageReturnLineFeeds() throws Exception {
    herdr.getLayout().withTab("ABC-1", true).showing("ABC-1", "one\ntwo");
    FakeSink sink = new FakeSink();

    var opened = (Reading.Read<WindowStream.WindowView>) stream.open("jagt", "ABC-1", 80, 24, sink);
    try (var _ = opened.value()) {

      assertThat(sink.next()).endsWith("one\r\ntwo");
    }
  }

  @Test
  void endsTheViewWhereItsThreadIsInterrupted() {
    herdr.getLayout().withTab("ABC-1", true).showing("ABC-1", "x");
    AtomicReference<String> ended = new AtomicReference<>();

    stream.open(
        "jagt",
        "ABC-1",
        80,
        24,
        new WindowStream.OutputSink() {
          @Override
          public void output(byte[] bytes) {
            Thread.currentThread().interrupt();
          }

          @Override
          public void ended(String cause) {
            ended.set(cause);
          }
        });

    await().atMost(WAIT_CEILING).until(() -> ended.get() != null);
    assertThat(ended.get()).contains("interrupted");
  }

  @Test
  void opensNoViewOfWindowsTheSessionDoesNotHold() {
    herdr.getLayout().withTab("ABC-2", true);

    assertThat(stream.open("jagt", "ABC-1", 80, 24, new FakeSink()))
        .isEqualTo(new Reading.Gone<>());
  }

  @Test
  @Tag("scenario:session-stream/a-window-cannot-be-read")
  void opensNoViewWhereTheSessionCannotBeListed() {
    herdr.refusing("workspace.list", "internal_error");

    assertThat(stream.open("jagt", "ABC-1", 80, 24, new FakeSink()))
        .isEqualTo(
            new Reading.Unreadable<>(
                Observation.Cause.FAILED,
                "herdr windows of jagt unreadable: internal_error: workspace.list refused"));
  }
}
