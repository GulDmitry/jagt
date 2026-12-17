package dev.jagt.orchestrator.stand;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

public final class ReviewRounds {

  private static final List<String> REVIEWS = List.of("code-review", "review-signals");

  private final StandHost host;
  private final LiveJagt live;
  private final Duration poll;

  ReviewRounds(StandSite site, LiveJagt live, Duration poll) {
    host = site.host();
    this.live = live;
    this.poll = poll;
  }

  public int actorNotes() {
    return (int)
        host.store().notes().allNotes().stream()
            .filter(note -> "actor".equals(note.path("kind").asString()))
            .count();
  }

  public boolean awaitActorNotes(int notes, Duration limit) {
    Instant deadline = StandClock.now().plus(limit);
    while (actorNotes() < notes && StandClock.now().isBefore(deadline)) {
      reviewNow();
      StandClock.pause(poll);
    }
    return actorNotes() >= notes;
  }

  public void reviewNow() {
    REVIEWS.forEach(live.engine().board()::run);
  }

  public void killJagtAfterFirstNote() {
    AtomicBoolean once = new AtomicBoolean();
    host.afterPost(() -> {
      if (once.compareAndSet(false, true)) {
        live.engine().terminate();
      }
    });
  }
}
