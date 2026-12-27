package dev.jagt.orchestrator.adapter.instance;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.adapter.process.ChildProcesses;
import dev.jagt.orchestrator.port.host.layout.Instance;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CopyStopTest {

  private final CopyStop stop = new CopyStop();

  @Test
  void endsTheProcessOfThePidFileAndRemovesTheWholeFolder(@TempDir Path parent) throws Exception {
    Path jar = FakeBoard.jar(parent.resolve("fake.jar"));
    CopyFolder folder = new CopyFolder(parent.resolve("t1"));
    new CopyStart(new ChildProcesses(), jar, stop, new FakeClock())
        .start(Instance.of("t1"), folder);
    long pid = folder.pid().orElseThrow();

    stop.stop(Instance.of("t1"), folder);

    assertThat(ProcessHandle.of(pid).filter(ProcessHandle::isAlive)).isEmpty();
    assertThat(folder.dir()).doesNotExist();
  }

  @Test
  void leavesProcessRunningThatIsAnotherCopysWhenThePidWasReused(@TempDir Path parent)
      throws Exception {
    Path jar = FakeBoard.jar(parent.resolve("fake.jar"));
    CopyFolder other = new CopyFolder(parent.resolve("t2"));
    new CopyStart(new ChildProcesses(), jar, stop, new FakeClock()).start(Instance.of("t2"), other);
    CopyFolder mine = new CopyFolder(parent.resolve("t1"));
    Files.createDirectories(mine.dir());
    Files.writeString(mine.pidFile(), other.pid().orElseThrow() + "\n");

    stop.stop(Instance.of("t1"), mine);

    try {
      assertThat(ProcessHandle.of(other.pid().orElseThrow()).filter(ProcessHandle::isAlive))
          .isPresent();
      assertThat(mine.dir()).doesNotExist();
    } finally {
      stop.stop(Instance.of("t2"), other);
    }
  }

  @Test
  void removesTheFolderOfCopyWhoseProcessIsAlreadyGone(@TempDir Path parent) throws Exception {
    CopyFolder folder = new CopyFolder(parent.resolve("t1"));
    Files.createDirectories(folder.data());
    Files.writeString(folder.pidFile(), "999999999\n");
    Files.writeString(folder.data().resolve("state.json"), "{}");

    stop.stop(Instance.of("t1"), folder);

    assertThat(folder.dir()).doesNotExist();
  }

  @Test
  void doesNothingForCopyThatHasNoFolder(@TempDir Path parent) throws Exception {
    stop.stop(Instance.of("t1"), new CopyFolder(parent.resolve("t1")));

    assertThat(parent.resolve("t1")).doesNotExist();
  }
}
