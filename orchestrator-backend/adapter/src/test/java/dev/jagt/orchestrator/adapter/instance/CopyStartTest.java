package dev.jagt.orchestrator.adapter.instance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.jagt.orchestrator.adapter.process.ChildProcesses;
import dev.jagt.orchestrator.port.host.layout.Instance;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CopyStartTest {

  private final CopyStop stop = new CopyStop();

  @Test
  void startsTheJarAsCopyOnFreePortWithItsOwnFolderAndFiles(@TempDir Path parent) throws Exception {
    Path jar = FakeBoard.jar(parent.resolve("fake.jar"));
    CopyFolder folder = new CopyFolder(parent.resolve("t1"));
    Instance copy = Instance.of("t1");

    int port = new CopyStart(new ChildProcesses(), jar, stop).start(copy, folder);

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

    new CopyStart(new ChildProcesses(), jar, stop).start(copy, folder);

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
  void takesFreshPortForEachCopy(@TempDir Path parent) throws Exception {
    Path jar = FakeBoard.jar(parent.resolve("fake.jar"));
    CopyFolder first = new CopyFolder(parent.resolve("t1"));
    CopyFolder second = new CopyFolder(parent.resolve("t2"));

    int one = new CopyStart(new ChildProcesses(), jar, stop).start(Instance.of("t1"), first);
    int two = new CopyStart(new ChildProcesses(), jar, stop).start(Instance.of("t2"), second);

    try {
      assertThat(one).isNotEqualTo(two);
    } finally {
      stop.stop(Instance.of("t1"), first);
      stop.stop(Instance.of("t2"), second);
    }
  }

  @Test
  void removesTheFolderAndSaysSoWhenTheJarNeverAnswers(@TempDir Path parent) {
    CopyFolder folder = new CopyFolder(parent.resolve("t1"));

    assertThatThrownBy(() ->
            new CopyStart(new ChildProcesses(), parent.resolve("missing.jar"), stop)
                .start(Instance.of("t1"), folder))
        .isInstanceOf(IOException.class)
        .hasMessageContaining("did not answer /state");
    assertThat(folder.dir()).doesNotExist();
  }
}
