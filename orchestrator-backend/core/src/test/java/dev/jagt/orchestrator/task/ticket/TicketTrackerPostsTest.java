package dev.jagt.orchestrator.task.ticket;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TicketTrackerPostsTest {

  private final TrackerPost taken =
      new TrackerPost(
          TrackerEvent.TAKEN, TrackerPost.State.DRAFT, new TrackerWrite("In Progress", ""));

  @Test
  void holdsNoPostWhereTheTaskNeverHadOne() {
    Ticket ticket = Ticket.builder().build();

    assertThat(ticket.hasPost(TrackerEvent.TAKEN)).isFalse();
  }

  @Test
  void keepsTheFirstPostOfAnEventWhenSecondOneComesForIt() {
    TrackerPost again =
        new TrackerPost(TrackerEvent.TAKEN, TrackerPost.State.POSTED, new TrackerWrite("", "x"));

    Ticket ticket = Ticket.builder().build().withPost(taken).withPost(again);

    assertThat(ticket.trackerPosts()).containsExactly(taken);
  }

  @Test
  void keepsOnePostPerEvent() {
    TrackerPost opened =
        new TrackerPost(
            TrackerEvent.REQUEST_OPENED, TrackerPost.State.DRAFT, new TrackerWrite("", "link"));

    Ticket ticket = Ticket.builder().build().withPost(taken).withPost(opened);

    assertThat(ticket.trackerPosts()).containsExactly(taken, opened);
  }

  @Test
  void movesThePostToTheStateNamed() {
    Ticket ticket =
        Ticket.builder()
            .build()
            .withPost(taken)
            .withPostState(TrackerEvent.TAKEN, TrackerPost.State.POSTED);

    assertThat(ticket.trackerPosts().getFirst().state()).isEqualTo(TrackerPost.State.POSTED);
    assertThat(ticket.hasPost(TrackerEvent.TAKEN)).isTrue();
  }

  @Test
  void movesOnlyThePostOfTheNamedEvent() {
    TrackerPost opened =
        new TrackerPost(
            TrackerEvent.REQUEST_OPENED, TrackerPost.State.DRAFT, new TrackerWrite("", "link"));

    Ticket ticket =
        Ticket.builder()
            .build()
            .withPost(taken)
            .withPost(opened)
            .withPostState(TrackerEvent.TAKEN, TrackerPost.State.POSTED);

    assertThat(ticket.trackerPosts())
        .containsExactly(
            new TrackerPost(TrackerEvent.TAKEN, TrackerPost.State.POSTED, taken.write()), opened);
  }

  @Test
  void holdsDraftOnlyWhilePostWaitsForApproval() {
    Ticket waiting = Ticket.builder().build().withPost(taken);
    Ticket sent = waiting.withPostState(TrackerEvent.TAKEN, TrackerPost.State.POSTED);

    assertThat(waiting.hasDraft()).isTrue();
    assertThat(sent.hasDraft()).isFalse();
  }
}
