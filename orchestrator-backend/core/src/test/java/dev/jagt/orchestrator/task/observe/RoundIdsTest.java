package dev.jagt.orchestrator.task.observe;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.review.RoundKey;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class RoundIdsTest {

  @Test
  void aGitTreeIsOneThreadAndOneNoteNamedByItsKey() {
    RoundKey key = RoundKey.of(RoundIds.forTree("t1"));

    assertThat(key.stored()).isEqualTo("thread t1 t1");
  }

  @Test
  void aReadCoversEveryThreadTheHeadAndEveryFailingJob() {
    RoundIds.Read read =
        new RoundIds.Read(
            List.of(
                new RoundIds.OpenThread(new HostId("t1"), new HostId("n1")),
                new RoundIds.OpenThread(new HostId("t2"), new HostId("n2"))),
            Optional.of(new HostId("abc123")),
            List.of(new HostId("j1")));

    assertThat(read.coverage()).isEqualTo(new Coverage(4, 4));
  }

  @Test
  void aReadWithNoHeadCoversOnlyItsThreadsAndJobs() {
    RoundIds.Read read =
        new RoundIds.Read(
            List.of(new RoundIds.OpenThread(new HostId("t1"), new HostId("n1"))),
            Optional.empty(),
            List.of(new HostId("j1")));

    assertThat(read.coverage()).isEqualTo(new Coverage(2, 2));
  }

  @Test
  void twoTreesAreNeverTheSameRound() {
    RoundKey first = RoundKey.of(RoundIds.forTree("t1"));
    RoundKey second = RoundKey.of(RoundIds.forTree("t2"));

    assertThat(first.sameAs(second)).isFalse();
  }
}
