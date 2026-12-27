package dev.jagt.orchestrator.task.observe;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.UncheckedIOException;
import org.junit.jupiter.api.Test;

class WritingTest {

  private final Writing written = new Writing.Written();
  private final Writing gone = new Writing.Gone("/removed");
  private final Writing unwritten = new Writing.Unwritten("disk full");

  @Test
  void aLandedWriteLeavesTheNextOneStanding() {
    assertThat(written.and(gone)).isEqualTo(gone);
    assertThat(written.and(unwritten)).isEqualTo(unwritten);
    assertThat(written.and(written)).isEqualTo(written);
  }

  @Test
  void aGoneWriteGivesWayOnlyToFailedOne() {
    assertThat(gone.and(written)).isEqualTo(gone);
    assertThat(gone.and(new Writing.Gone("/other"))).isEqualTo(gone);
    assertThat(gone.and(unwritten)).isEqualTo(unwritten);
  }

  @Test
  void onlyFailedWriteThrowsWhenAskedTo() {
    written.orThrow("kept");
    gone.orThrow("kept");

    assertThatThrownBy(() -> unwritten.orThrow("cannot keep ABC-42"))
        .isInstanceOf(UncheckedIOException.class)
        .hasMessage("cannot keep ABC-42")
        .hasRootCauseMessage("disk full");
  }

  @Test
  void aFailedWriteStandsWhateverFollows() {
    assertThat(unwritten.and(written)).isEqualTo(unwritten);
    assertThat(unwritten.and(gone)).isEqualTo(unwritten);
    assertThat(unwritten.and(new Writing.Unwritten("other"))).isEqualTo(unwritten);
  }
}
