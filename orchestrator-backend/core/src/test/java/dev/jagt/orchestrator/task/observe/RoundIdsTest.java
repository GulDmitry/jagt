package dev.jagt.orchestrator.task.observe;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.review.RoundKey;
import org.junit.jupiter.api.Test;

class RoundIdsTest {

  @Test
  void aGitTreeIsOneThreadAndOneNoteNamedByItsKey() {
    RoundKey key = RoundKey.of(RoundIds.forTree("t1"));

    assertThat(key.stored()).isEqualTo("thread t1 t1");
  }

  @Test
  void twoTreesAreNeverTheSameRound() {
    RoundKey first = RoundKey.of(RoundIds.forTree("t1"));
    RoundKey second = RoundKey.of(RoundIds.forTree("t2"));

    assertThat(first.sameAs(second)).isFalse();
  }
}
