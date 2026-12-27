package dev.jagt.orchestrator.job.refine.proposal;

import static dev.jagt.orchestrator.job.refine.proposal.TestClassedItemBuilder.classedItem;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.testing.FakeClock;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ClustersEdgeTest {

  private static final long DAY = 86_400_000L;

  private final FakeClock clock = new FakeClock();
  private final Clusters clusters = new Clusters(clock);
  private final long now = clock.millis();

  @Test
  @Tag("scenario:refine/an-accepted-fix-matches-nothing")
  void namesTheFixAcceptedExactlyTheConfiguredDaysAgo() {
    List<ClassEvent> events =
        List.of(
            new ClassEvent(
                "a", ClassEvent.Kind.ACCEPTED, now - 180 * DAY, "https://host.invalid/r/1"));

    assertThat(clusters.unmatched(List.of(), events, 180))
        .containsExactly(new Removal("a", "https://host.invalid/r/1"));
  }

  @Test
  @Tag("scenario:refine/an-accepted-fix-matches-nothing")
  void namesNoFixWhereAnItemCameExactlyTheConfiguredDaysAgo() {
    List<ClassedItem> all =
        List.of(classedItem().withTask("ABC-1").withAt(now - 180 * DAY).build());
    List<ClassEvent> events =
        List.of(
            new ClassEvent(
                "a", ClassEvent.Kind.ACCEPTED, now - 200 * DAY, "https://host.invalid/r/1"));

    assertThat(clusters.unmatched(all, events, 180)).isEmpty();
  }

  @Test
  @Tag("scenario:refine/a-fix-is-accepted")
  void proposesNothingForAcceptedFixWhoseOnlyItemCameAtTheMomentOfTheFix() {
    List<ClassedItem> all = List.of(classedItem().withTask("ABC-1").withAt(now - DAY).build());
    List<ClassEvent> events =
        List.of(
            new ClassEvent("a", ClassEvent.Kind.ACCEPTED, now - DAY, "https://host.invalid/r/1"));

    assertThat(clusters.past(all, events, 1, 30)).isEmpty();
  }
}
