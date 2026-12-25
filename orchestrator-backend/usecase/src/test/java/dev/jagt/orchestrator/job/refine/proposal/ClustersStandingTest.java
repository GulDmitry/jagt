package dev.jagt.orchestrator.job.refine.proposal;

import static dev.jagt.orchestrator.job.refine.proposal.TestClassedItemBuilder.classedItem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import dev.jagt.orchestrator.testing.FakeClock;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ClustersStandingTest {

  private static final long DAY = 86_400_000L;

  private final FakeClock clock = new FakeClock();
  private final Clusters clusters = new Clusters(clock);
  private final long now = clock.millis();

  @Test
  @Tag("scenario:refine/a-request-is-open")
  void proposesNothingWhereTheClassHasAnOpenRequest() {
    List<ClassedItem> all =
        List.of(
            classedItem().withTask("ABC-1").withAt(now - 6 * DAY).build(),
            classedItem().withTask("ABC-2").withAt(now - 5 * DAY).build(),
            classedItem().withTask("ABC-3").withAt(now - 4 * DAY).build());
    List<ClassEvent> events =
        List.of(new ClassEvent("a", ClassEvent.Kind.PROPOSED, now, "https://host.invalid/r/1"));

    assertThat(clusters.past(all, events, 3, 30)).isEmpty();
  }

  @Test
  @Tag("scenario:refine/a-fix-is-accepted")
  void proposesNothingForClassWhoseAcceptedFixHasNoLaterItem() {
    List<ClassedItem> all =
        List.of(
            classedItem().withTask("ABC-1").withAt(now - 9 * DAY).build(),
            classedItem().withTask("ABC-2").withAt(now - 8 * DAY).build(),
            classedItem().withTask("ABC-3").withAt(now - 7 * DAY).build());
    List<ClassEvent> events =
        List.of(new ClassEvent("a", ClassEvent.Kind.ACCEPTED, now, "https://host.invalid/r/1"));

    assertThat(clusters.past(all, events, 3, 30)).isEmpty();
  }

  @ParameterizedTest
  @CsvSource({"ACCEPTED,true", "KEPT,true", "REMOVED,false"})
  @Tag("scenario:refine/a-fix-does-not-hold")
  @Tag("scenario:refine/a-removal-is-settled")
  void clustersItemsAfterFixMarkedRecurredUnlessItWasRemoved(
      ClassEvent.Kind standing, boolean recurred) {
    List<ClassedItem> all =
        List.of(
            classedItem().withTask("ABC-1").withAt(now - 9 * DAY).build(),
            classedItem().withTask("ABC-2").withAt(now - 3 * DAY).build(),
            classedItem().withTask("ABC-3").withAt(now - 2 * DAY).build(),
            classedItem().withTask("ABC-4").withAt(now - DAY).build());
    List<ClassEvent> events =
        List.of(new ClassEvent("a", standing, now - 5 * DAY, "https://host.invalid/r/1"));

    List<Cluster> past = clusters.past(all, events, 3, 30);

    assertThat(past).extracting(Cluster::recurred).containsExactly(recurred);
    assertThat(past.getFirst().items()).hasSize(3);
  }

  @Test
  @Tag("scenario:refine/a-proposal-is-rejected")
  void proposesNothingForRejectedClassPastOnlyTheThreshold() {
    List<ClassedItem> all =
        List.of(
            classedItem().withTask("ABC-1").withAt(now - 9 * DAY).build(),
            classedItem().withTask("ABC-2").withAt(now - 8 * DAY).build(),
            classedItem().withTask("ABC-3").withAt(now - 3 * DAY).build(),
            classedItem().withTask("ABC-4").withAt(now - 2 * DAY).build(),
            classedItem().withTask("ABC-5").withAt(now - DAY).build());
    List<ClassEvent> events =
        List.of(new ClassEvent("a", ClassEvent.Kind.REJECTED, now - 5 * DAY, "too broad"));

    assertThat(clusters.past(all, events, 3, 30)).isEmpty();
  }

  @Test
  @Tag("scenario:refine/a-proposal-is-rejected")
  void clustersRejectedClassAgainOnSixTasksSinceTheRejection() {
    List<ClassedItem> all =
        List.of(
            classedItem().withTask("ABC-11").withAt(now - 16 * DAY).build(),
            classedItem().withTask("ABC-12").withAt(now - 15 * DAY).build(),
            classedItem().withTask("ABC-13").withAt(now - 14 * DAY).build(),
            classedItem().withTask("ABC-14").withAt(now - 13 * DAY).build(),
            classedItem().withTask("ABC-15").withAt(now - 12 * DAY).build(),
            classedItem().withTask("ABC-16").withAt(now - 11 * DAY).build());
    List<ClassEvent> events =
        List.of(
            new ClassEvent(
                "a",
                ClassEvent.Kind.REJECTED,
                now - 17 * DAY,
                "https://host.invalid/r/1",
                "too broad"));

    assertThat(clusters.past(all, events, 3, 30))
        .extracting(Cluster::key, Cluster::rejection)
        .containsExactly(tuple("a", "too broad"));
  }

  @Test
  @Tag("scenario:refine/an-accepted-fix-matches-nothing")
  void namesTheRequestOfAcceptedFixNoItemMatchedForTheConfiguredDays() {
    List<ClassedItem> all =
        List.of(classedItem().withKey("b").withTask("ABC-1").withAt(now - 10 * DAY).build());
    List<ClassEvent> events =
        List.of(
            new ClassEvent(
                "a", ClassEvent.Kind.ACCEPTED, now - 200 * DAY, "https://host.invalid/r/1"),
            new ClassEvent(
                "b", ClassEvent.Kind.ACCEPTED, now - 200 * DAY, "https://host.invalid/r/2"),
            new ClassEvent(
                "c", ClassEvent.Kind.ACCEPTED, now - 20 * DAY, "https://host.invalid/r/3"));

    assertThat(clusters.unmatched(all, events, 180))
        .containsExactly(new Removal("a", "https://host.invalid/r/1"));
  }

  @ParameterizedTest
  @CsvSource({"REMOVAL", "REMOVED", "KEPT"})
  @Tag("scenario:refine/a-removal-is-settled")
  void namesNoFixForRemovalOnceItsRemovalIsRequested(ClassEvent.Kind requested) {
    List<ClassEvent> events =
        List.of(
            new ClassEvent(
                "a", ClassEvent.Kind.ACCEPTED, now - 200 * DAY, "https://host.invalid/r/1"),
            new ClassEvent("a", requested, now - DAY, "https://host.invalid/r/2"));

    assertThat(clusters.unmatched(List.of(), events, 180)).isEmpty();
  }

  @Test
  @Tag("scenario:refine/a-removal-is-requested")
  void proposesNothingWhereTheClassHasAnOpenRemovalRequest() {
    List<ClassedItem> all =
        List.of(
            classedItem().withTask("ABC-1").withAt(now - 3 * DAY).build(),
            classedItem().withTask("ABC-2").withAt(now - 2 * DAY).build(),
            classedItem().withTask("ABC-3").withAt(now - DAY).build());
    List<ClassEvent> events =
        List.of(
            new ClassEvent(
                "a", ClassEvent.Kind.REMOVAL, now - 5 * DAY, "https://host.invalid/r/2"));

    assertThat(clusters.past(all, events, 3, 30)).isEmpty();
  }

  @Test
  void awaitsRemovalRequestOfClassWhoseNewestEventIsRemoval() {
    List<ClassEvent> events =
        List.of(
            new ClassEvent(
                "a", ClassEvent.Kind.ACCEPTED, now - 200 * DAY, "https://host.invalid/r/1"),
            new ClassEvent("a", ClassEvent.Kind.REMOVAL, now - DAY, "https://host.invalid/r/2"));

    assertThat(clusters.awaiting(events))
        .extracting(ClassEvent::detail)
        .containsExactly("https://host.invalid/r/2");
  }

  @Test
  void awaitsRequestOfEachClassWhoseNewestEventIsProposal() {
    List<ClassEvent> events =
        List.of(
            new ClassEvent("b", ClassEvent.Kind.PROPOSED, now - 3, "https://host.invalid/r/2"),
            new ClassEvent("a", ClassEvent.Kind.PROPOSED, now - 2, "https://host.invalid/r/1"),
            new ClassEvent("c", ClassEvent.Kind.PROPOSED, now - 4, "https://host.invalid/r/3"),
            new ClassEvent("c", ClassEvent.Kind.REJECTED, now - 1, "https://host.invalid/r/3"));

    assertThat(clusters.awaiting(events)).extracting(ClassEvent::key).containsExactly("a", "b");
  }
}
