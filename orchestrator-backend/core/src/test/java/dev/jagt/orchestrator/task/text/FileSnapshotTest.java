package dev.jagt.orchestrator.task.text;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FileSnapshotTest {

  @TempDir private Path dir;

  @Test
  void readsAnUnchangedFileOnce() throws IOException {
    Path file = dir.resolve("log");
    Files.writeString(file, "one");
    AtomicInteger reads = new AtomicInteger();
    FileSnapshot<String> snapshot = new FileSnapshot<>();

    snapshot.read(file, _ -> "v" + reads.incrementAndGet());
    String second = snapshot.read(file, _ -> "v" + reads.incrementAndGet());

    assertThat(second).isEqualTo("v1");
    assertThat(reads).hasValue(1);
  }

  @Test
  void readsAgainWhenTheFileGrew() throws IOException {
    Path file = dir.resolve("log");
    Files.writeString(file, "one");
    AtomicInteger reads = new AtomicInteger();
    FileSnapshot<String> snapshot = new FileSnapshot<>();
    snapshot.read(file, _ -> "v" + reads.incrementAndGet());

    Files.writeString(file, "three");
    String second = snapshot.read(file, _ -> "v" + reads.incrementAndGet());

    assertThat(second).isEqualTo("v2");
    assertThat(reads).hasValue(2);
  }

  @Test
  void readsAgainWhenTheFileWasTouchedAtTheSameSize() throws IOException {
    Path file = dir.resolve("log");
    Files.writeString(file, "one");
    Files.setLastModifiedTime(file, FileTime.fromMillis(1_000_000));
    AtomicInteger reads = new AtomicInteger();
    FileSnapshot<String> snapshot = new FileSnapshot<>();
    snapshot.read(file, _ -> "v" + reads.incrementAndGet());

    Files.writeString(file, "two");
    Files.setLastModifiedTime(file, FileTime.fromMillis(2_000_000));
    String second = snapshot.read(file, _ -> "v" + reads.incrementAndGet());

    assertThat(second).isEqualTo("v2");
    assertThat(reads).hasValue(2);
  }

  @Test
  void servesWhatWasWrittenWithoutReadingItBack() throws IOException {
    Path file = dir.resolve("log");
    Files.writeString(file, "written");
    AtomicInteger reads = new AtomicInteger();
    FileSnapshot<String> snapshot = new FileSnapshot<>();

    snapshot.remember(file, "as parsed");
    String held = snapshot.read(file, _ -> "v" + reads.incrementAndGet());

    assertThat(held).isEqualTo("as parsed");
    assertThat(reads).hasValue(0);
  }
}
