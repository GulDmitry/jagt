package dev.jagt.orchestrator.adapter.instance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.adapter.process.ChildProcesses;
import dev.jagt.orchestrator.port.host.layout.Instance;
import dev.jagt.orchestrator.testing.FakeClock;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CopyStartTest {

  private final CopyStop stop = new CopyStop();

  @Test
  void startsTheJarAsCopyOnFreePortWithItsOwnFolderAndFiles(@TempDir Path parent) throws Exception {
    Path jar = FakeBoard.jar(parent.resolve("fake.jar"));
    CopyFolder folder = new CopyFolder(parent.resolve("t1"));
    Instance copy = Instance.of("t1");

    int port = new CopyStart(new ChildProcesses(), jar, stop, new FakeClock()).start(copy, folder);

    URI args = URI.create("http://127.0.0.1:" + port + "/args");
    try (InputStream served = args.toURL().openStream()) {
      assertThat(port).isNotEqualTo(8290).isPositive();
      assertThat(new String(served.readAllBytes(), StandardCharsets.UTF_8))
          .contains(
              "--orchestrator.instance=t1",
              "--orchestrator.data=" + folder.data(),
              "--orchestrator.state-file=" + folder.data().resolve("jagt/state.json"),
              "--orchestrator.config-file=" + folder.config(),
              "--server.port=" + port);
      assertThat(folder.portFile()).hasContent(port + "\n");
      assertThat(folder.pid()).isPresent();
    } finally {
      stop.stop(copy, folder);
    }
  }

  @Test
  void writesTheConfigThatOpensNoWindowShowsNoBannerAndReachesNoTrackerOrCodeHost(
      @TempDir Path parent) throws Exception {
    Path jar = FakeBoard.jar(parent.resolve("fake.jar"));
    CopyFolder folder = new CopyFolder(parent.resolve("t1"));
    Instance copy = Instance.of("t1");

    new CopyStart(new ChildProcesses(), jar, stop, new FakeClock()).start(copy, folder);

    try {
      assertThat(folder.config())
          .content()
          .contains("terminal: none", "notifier: none", "codeHost: none", "onStop: end")
          .contains("mode: off");
    } finally {
      stop.stop(copy, folder);
    }
  }

  @Test
  void writesTheConfigThatRunsTheCopyWithoutMasterSoStartFindsEveryRequiredChoice(
      @TempDir Path parent) throws Exception {
    Path jar = FakeBoard.jar(parent.resolve("fake.jar"));
    CopyFolder folder = new CopyFolder(parent.resolve("t1"));
    Instance copy = Instance.of("t1");

    new CopyStart(new ChildProcesses(), jar, stop, new FakeClock()).start(copy, folder);

    try {
      assertThat(folder.config())
          .content()
          .contains("roles:\n    master:\n      mode: \"off\"\n      mine: []");
    } finally {
      stop.stop(copy, folder);
    }
  }

  @Test
  void takesFreshPortForEachCopy(@TempDir Path parent) throws Exception {
    Path jar = FakeBoard.jar(parent.resolve("fake.jar"));
    CopyFolder first = new CopyFolder(parent.resolve("t1"));
    CopyFolder second = new CopyFolder(parent.resolve("t2"));

    int one =
        new CopyStart(new ChildProcesses(), jar, stop, new FakeClock())
            .start(Instance.of("t1"), first);
    int two =
        new CopyStart(new ChildProcesses(), jar, stop, new FakeClock())
            .start(Instance.of("t2"), second);

    try {
      assertThat(one).isNotEqualTo(two);
    } finally {
      stop.stop(Instance.of("t1"), first);
      stop.stop(Instance.of("t2"), second);
    }
  }

  @Test
  void refusesCopyWhoseTwoMinutesHaveEndedBeforeItsFirstPoll(@TempDir Path parent)
      throws Exception {
    Path jar = FakeBoard.jar(parent.resolve("fake.jar"));
    CopyFolder folder = new CopyFolder(parent.resolve("t1"));
    Clock clock = mock(Clock.class);
    when(clock.instant())
        .thenReturn(Instant.parse("2026-01-01T00:00:00Z"), Instant.parse("2026-01-01T00:02:00Z"));

    assertThatThrownBy(() ->
            new CopyStart(new ChildProcesses(), jar, stop, clock).start(Instance.of("t1"), folder))
        .isInstanceOf(IOException.class)
        .hasMessageContaining("did not answer /state");
    assertThat(folder.dir()).doesNotExist();
  }

  @Test
  void pollsCopyWhoseTwoMinutesHaveNotEndedYet(@TempDir Path parent) throws Exception {
    Path jar = FakeBoard.jar(parent.resolve("fake.jar"));
    CopyFolder folder = new CopyFolder(parent.resolve("t1"));
    Clock clock = mock(Clock.class);
    when(clock.instant())
        .thenReturn(
            Instant.parse("2026-01-01T00:00:00Z"), Instant.parse("2026-01-01T00:01:59.999Z"));

    int port =
        new CopyStart(new ChildProcesses(), jar, stop, clock).start(Instance.of("t1"), folder);

    try {
      assertThat(port).isPositive();
    } finally {
      stop.stop(Instance.of("t1"), folder);
    }
  }

  @Test
  void removesTheFolderAndSaysSoWhenTheJarNeverAnswers(@TempDir Path parent) {
    CopyFolder folder = new CopyFolder(parent.resolve("t1"));

    assertThatThrownBy(() ->
            new CopyStart(
                    new ChildProcesses(), parent.resolve("missing.jar"), stop, new FakeClock())
                .start(Instance.of("t1"), folder))
        .isInstanceOf(IOException.class)
        .hasMessageContaining("did not answer /state");
    assertThat(folder.dir()).doesNotExist();
  }
}
