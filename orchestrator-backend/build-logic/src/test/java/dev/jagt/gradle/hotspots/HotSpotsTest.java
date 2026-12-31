package dev.jagt.gradle.hotspots;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.jagt.gradle.exec.Git;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.gradle.api.GradleException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HotSpotsTest {

  private static final Instant NOW = Instant.parse("2026-11-25T00:00:00Z");
  private static final Instant RECENT = Instant.parse("2026-11-20T00:00:00Z");
  private static final String FIX = "fix\n\nDefect-family: A";
  private static final String HOT = "m/src/main/java/a/Hot.java";

  @Test
  void failsNamingTheClassAndCountWhenOneClassHoldsMoreFixesThanTheCeiling(@TempDir Path root)
      throws Exception {
    TestHistoryBuilder.in(root)
        .commit(HOT, RECENT, FIX)
        .commit(HOT, RECENT, FIX)
        .commit(HOT, RECENT, FIX);

    List<HotSpots.Spot> top =
        new HotSpots(root, new Git(root), NOW).top();

    assertThatThrownBy(() -> HotSpots.enforce(top, 2))
        .isInstanceOf(GradleException.class)
        .hasMessageContaining("Hot has 3 fix commits");
  }

  @Test
  void failsAskingToLowerTheCeilingWhenTheTopCountFellBelowIt(@TempDir Path root) throws Exception {
    TestHistoryBuilder.in(root).commit(HOT, RECENT, FIX);

    List<HotSpots.Spot> top =
        new HotSpots(root, new Git(root), NOW).top();

    assertThatThrownBy(() -> HotSpots.enforce(top, 2))
        .isInstanceOf(GradleException.class)
        .hasMessageContaining("lower hotSpots.max to 1");
  }

  @Test
  void failsNamingTheMissingHistoryWhenTheCheckoutIsShallow(
      @TempDir Path root, @TempDir Path clones) throws Exception {
    TestHistoryBuilder source = TestHistoryBuilder.in(root).commit(HOT, RECENT, FIX);
    Path shallow = clones.resolve("shallow");
    source.shallowCloneTo(shallow);

    HotSpots hotSpots = new HotSpots(shallow, new Git(shallow), NOW);

    assertThatThrownBy(hotSpots::top)
        .isInstanceOf(GradleException.class)
        .hasMessageContaining("shallow");
  }

  @Test
  void ranksClassesByDistinctFamiliesNotByFixCommitsAndIgnoresFamilyL(@TempDir Path root)
      throws Exception {
    String wide = "m/src/main/java/a/Wide.java";
    TestHistoryBuilder.in(root)
        .commit(HOT, RECENT, FIX)
        .commit(HOT, RECENT, FIX)
        .commit(HOT, RECENT, FIX)
        .commit(wide, RECENT, "fix\n\nDefect-family: B")
        .commit(wide, RECENT, "fix\n\nDefect-family: C, A")
        .commit(wide, RECENT, "test fix\n\nDefect-family: L");

    List<HotSpots.Spot> top =
        new HotSpots(root, new Git(root), NOW).topByFamilies();

    assertThat(top).extracting(HotSpots.Spot::name).containsExactly("Wide", "Hot");
    assertThat(top.getFirst().familyLines()).containsExactly("Wide A", "Wide B", "Wide C");
  }

  @Test
  void countsOnlyMainSourceFixesOfTheWindowOtherThanFamilyL(@TempDir Path root) throws Exception {
    TestHistoryBuilder.in(root)
        .commit(HOT, Instant.parse("2026-09-01T00:00:00Z"), FIX)
        .commit(HOT, RECENT, FIX)
        .commit(HOT, RECENT, "test fix\n\nDefect-family: L")
        .commit("m/src/test/java/a/HotTest.java", RECENT, FIX)
        .commit("m/src/main/java/a/Cold.java", RECENT, "feature");

    List<HotSpots.Spot> top =
        new HotSpots(root, new Git(root), NOW).top();

    assertThat(top).extracting(HotSpots.Spot::line).containsExactly("Hot 1 3");
  }

  @Test
  void countsFamilyLineFollowedByCoAuthorParagraph(@TempDir Path root) throws Exception {
    TestHistoryBuilder.in(root)
        .commit(
            HOT, RECENT, "fix\n\nDefect-family: B\n\nCo-Authored-By: A Person <a@example.test>");

    List<HotSpots.Spot> top =
        new HotSpots(root, new Git(root), NOW).topByFamilies();

    assertThat(top.stream().flatMap(HotSpots.Spot::familyLines)).containsExactly("Hot B");
  }

  @Test
  void countsFamilyLineEndingBodyWithoutFinalNewline(@TempDir Path root) throws Exception {
    TestHistoryBuilder.in(root).commitVerbatim(HOT, RECENT, "fix\n\nDefect-family: B");

    List<HotSpots.Spot> top =
        new HotSpots(root, new Git(root), NOW).topByFamilies();

    assertThat(top.stream().flatMap(HotSpots.Spot::familyLines)).containsExactly("Hot B");
  }

  @Test
  void countsOneCommitOnceInEveryFamilyItNamesOtherThanFamilyL(@TempDir Path root)
      throws Exception {
    TestHistoryBuilder.in(root)
        .commit(HOT, RECENT, "fix\n\nDefect-family: K\nDefect-family: H\nDefect-family: L");

    List<HotSpots.Spot> top =
        new HotSpots(root, new Git(root), NOW).topByFamilies();

    assertThat(top).extracting(HotSpots.Spot::line).containsExactly("Hot 1 1");
    assertThat(top.stream().flatMap(HotSpots.Spot::familyLines)).containsExactly("Hot H", "Hot K");
  }

  @Test
  void countsOnlyFilesOfCommitWithFamilyLineOfItsOwn(@TempDir Path root) throws Exception {
    String cold = "m/src/main/java/a/Cold.java";
    TestHistoryBuilder.in(root)
        .commit(cold, RECENT, "a fix carries Defect-family: B")
        .commit(HOT, RECENT, FIX + "\n\n" + cold);

    List<HotSpots.Spot> top =
        new HotSpots(root, new Git(root), NOW).top();

    assertThat(top).extracting(HotSpots.Spot::line).containsExactly("Hot 1 1");
  }
}
