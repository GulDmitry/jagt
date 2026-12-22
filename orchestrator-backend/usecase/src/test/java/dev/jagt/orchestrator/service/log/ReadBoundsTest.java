package dev.jagt.orchestrator.service.log;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReadBoundsTest {

  @Test
  void keepsTextThatFitsItsCap() {
    assertThat(ReadBounds.oldest("abcde", 5)).isEqualTo("abcde");
    assertThat(ReadBounds.newest("abcde", 5)).isEqualTo("abcde");
  }

  @Test
  void keepsTheStartAndCountsWhatItCutOffTheEnd() {
    assertThat(ReadBounds.oldest("abcdefgh", 5)).isEqualTo("abcde… 3 more characters");
  }

  @Test
  void keepsTheEndAndCountsWhatItCutOffTheStart() {
    assertThat(ReadBounds.newest("abcdefgh", 5)).isEqualTo("… 3 earlier characters\ndefgh");
  }

  @Test
  void keepsWholeFileThatFitsTheCeiling(@TempDir Path dir) throws Exception {
    Path file = Files.writeString(dir.resolve("a.log"), "one\ntwo\n");

    assertThat(ReadBounds.lastLines(file, 100)).isEqualTo("one\ntwo\n");
  }

  @Test
  void dropsTheHalfLineTheCeilingCutsInto(@TempDir Path dir) throws Exception {
    Path file = Files.writeString(dir.resolve("a.log"), "one\ntwo\nthree\n");

    assertThat(ReadBounds.lastLines(file, 10)).isEqualTo("three\n");
  }

  @Test
  void answersNothingWhereTheCeilingHoldsNoWholeLine(@TempDir Path dir) throws Exception {
    Path file = Files.writeString(dir.resolve("a.log"), "one\ntwo-hundred-characters-long");

    assertThat(ReadBounds.lastLines(file, 5)).isEmpty();
  }

  @Test
  void keepsTheNewestLinesOfTextAndCountsTheEarlierOnes() {
    assertThat(ReadBounds.newestLines("a\nb\nc\nd", 2)).isEqualTo("… 2 earlier lines\nc\nd");
  }

  @Test
  void keepsAllLinesOfTextThatFitsItsCap() {
    assertThat(ReadBounds.newestLines("a\nb", 2)).isEqualTo("a\nb");
  }

  @Test
  void readsOnlyTheLastWholeLinesOfRecordPastItsWindow(@TempDir Path dir) throws Exception {
    Path file = Files.writeString(dir.resolve("a.txt"), "old\n" + "x\n".repeat(40_000));

    assertThat(ReadBounds.recordLines(file)).hasSizeBetween(32_000, 32_768).doesNotContain("old");
  }

  @Test
  void cutsDescriptionPast300CharactersAndCountsWhatItCut() {
    assertThat(ReadBounds.description("x".repeat(400)))
        .isEqualTo("x".repeat(300) + "… 100 more characters");
  }
}
