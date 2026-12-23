package dev.jagt.orchestrator.adapter.assistant;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ResultSizesTest {

  @Test
  void sumsEveryResultSizeTheHookAppended(@TempDir Path folder) throws IOException {
    Path file = Files.writeString(folder.resolve("f1.sizes"), "     120\n  30\n\n7\n");

    assertThat(new ResultSizes(file).total()).isEqualTo(157);
  }

  @Test
  void countsNothingWhereNoHookRan(@TempDir Path folder) {

    assertThat(new ResultSizes(folder.resolve("none.sizes")).total()).isZero();
  }

  @Test
  void countsNothingWhereLineIsNotNumber(@TempDir Path folder) throws IOException {
    Path file = Files.writeString(folder.resolve("f1.sizes"), "120\nwc: no such file\n");

    assertThat(new ResultSizes(file).total()).isZero();
  }

  @Test
  void countsNothingWhereTheFileCannotBeRead(@TempDir Path folder) throws IOException {
    Path stuck = Files.createDirectory(folder.resolve("f1.sizes"));

    assertThat(new ResultSizes(stuck).total()).isZero();
  }

  @Test
  void removesTheFileOnceDiscarded(@TempDir Path folder) throws IOException {
    Path file = Files.writeString(folder.resolve("f1.sizes"), "120\n");

    new ResultSizes(file).discard();

    assertThat(file).doesNotExist();
  }

  @Test
  void leavesWhatItCannotRemove(@TempDir Path folder) throws IOException {
    Path stuck = Files.createDirectory(folder.resolve("f1.sizes"));
    Files.writeString(stuck.resolve("held"), "x");

    new ResultSizes(stuck).discard();

    assertThat(stuck).isNotEmptyDirectory();
  }

  @Test
  void discardsNothingWhereNoHookRan(@TempDir Path folder) {
    Path file = folder.resolve("none.sizes");

    new ResultSizes(file).discard();

    assertThat(file).doesNotExist();
  }
}
