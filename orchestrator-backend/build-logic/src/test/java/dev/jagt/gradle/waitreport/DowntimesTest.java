package dev.jagt.gradle.waitreport;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DowntimesTest {

  @Test
  void readsOneStretchPerLine(@TempDir Path dir) throws Exception {
    Path file = dir.resolve("downtimes");
    Files.writeString(file, "1000 5000\n8000 9000\n");

    Downtimes downtimes = Downtimes.read(file);

    assertThat(downtimes.stretches())
        .containsExactly(new Downtimes.Stretch(1000, 5000), new Downtimes.Stretch(8000, 9000));
  }

  @Test
  void holdsNoStretchWhereNoFileWasWritten(@TempDir Path dir) {
    Downtimes downtimes = Downtimes.read(dir.resolve("downtimes"));

    assertThat(downtimes.stretches()).isEmpty();
  }

  @Test
  void countsOnlyTheTimeInsideTheWindow() {
    Downtimes downtimes = new Downtimes(List.of(new Downtimes.Stretch(1000, 5000)));

    assertThat(downtimes.overlap(3000, 10000)).isEqualTo(2000);
  }
}
