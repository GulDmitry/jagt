package dev.jagt.orchestrator.job.refine.proposal;

import static dev.jagt.orchestrator.job.refine.proposal.TestClassedItemBuilder.classedItem;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.testing.FakeClock;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ClustersTest {

  private static final long DAY = 86_400_000L;

  private final FakeClock clock = new FakeClock();
  private final Clusters clusters = new Clusters(clock);
  private final long now = clock.millis();

  @Test
  @Tag("scenario:refine/a-class-recurs")
  void clustersClassSeenOnThreeTasksInThirtyDays() {
    List<ClassedItem> all =
        List.of(
            classedItem().withTask("ABC-1").withAt(now - 3 * DAY).build(),
            classedItem().withTask("ABC-2").withAt(now - 2 * DAY).build(),
            classedItem().withTask("ABC-3").withAt(now - DAY).build());

    List<Cluster> past = clusters.past(all, List.of(), 3, 30);

    assertThat(past).extracting(Cluster::key).containsExactly("a");
    assertThat(past.getFirst().items()).hasSize(3);
  }

  @Test
  void leavesClassSeenOnTwoTasksWatching() {
    List<ClassedItem> all =
        List.of(
            classedItem().withTask("ABC-1").withAt(now - 2 * DAY).build(),
            classedItem().withTask("ABC-2").withAt(now - DAY).build());

    assertThat(clusters.past(all, List.of(), 3, 30)).isEmpty();
  }

  @Test
  void countsOneTaskOnceWhateverTheItemsItRecorded() {
    List<ClassedItem> all =
        List.of(
            classedItem().withAt(now - 3 * DAY).build(),
            classedItem().withAt(now - 2 * DAY).build(),
            classedItem().withAt(now - DAY).build());

    assertThat(clusters.past(all, List.of(), 3, 30)).isEmpty();
  }

  @Test
  void ignoresItemsOlderThanTheWindow() {
    List<ClassedItem> all =
        List.of(
            classedItem().withTask("ABC-1").withAt(now - 40 * DAY).build(),
            classedItem().withTask("ABC-2").withAt(now - 2 * DAY).build(),
            classedItem().withTask("ABC-3").withAt(now - DAY).build());

    assertThat(clusters.past(all, List.of(), 3, 30)).isEmpty();
  }

  @Test
  @Tag("scenario:refine/a-class-recurs")
  void countsItemRecordedExactlyAtTheStartOfTheWindow() {
    List<ClassedItem> all =
        List.of(
            classedItem().withTask("ABC-1").withAt(now - 30 * DAY).build(),
            classedItem().withTask("ABC-2").withAt(now - 2 * DAY).build(),
            classedItem().withTask("ABC-3").withAt(now - DAY).build());

    assertThat(clusters.past(all, List.of(), 3, 30)).extracting(Cluster::key).containsExactly("a");
  }

  @Test
  @Tag("scenario:refine/an-item-is-classed")
  void takesTheKindOfTheFirstItemNamingOneWhateverEarlierItemsSaid() {
    List<ClassedItem> all =
        List.of(
            classedItem().withTask("ABC-1").withAt(now - 2 * DAY).build(),
            classedItem().withTask("ABC-2").withKind("security").withAt(now - DAY).build());

    assertThat(clusters.past(all, List.of(), 3, 30))
        .singleElement()
        .extracting(Cluster::kind)
        .isEqualTo("security");
  }

  @Test
  @Tag("scenario:refine/a-security-class-is-urgent")
  void clustersSecurityAtOnce() {
    List<ClassedItem> all = List.of(classedItem().withKind("security").withAt(now - DAY).build());

    assertThat(clusters.past(all, List.of(), 3, 30)).extracting(Cluster::key).containsExactly("a");
  }

  @Test
  void listsSecurityAndDataBeforeTheOthers() {
    List<ClassedItem> all =
        List.of(
            classedItem().withAt(now - 2 * DAY).build(),
            classedItem().withKey("b").withKind("data").withAt(now - DAY).build());

    assertThat(clusters.past(all, List.of(), 1, 30))
        .extracting(Cluster::key)
        .containsExactly("b", "a");
  }
}
