package dev.jagt.orchestrator.task.review;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.observe.HostId;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.RoundIds;
import dev.jagt.orchestrator.task.observe.RoundIds.OpenThread;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class RoundKeyTest {

  private static final OpenThread FIRST = new OpenThread(new HostId("t1"), new HostId("101"));
  private static final OpenThread SECOND = new OpenThread(new HostId("t2"), new HostId("202"));

  @Test
  void unreadIdsGiveAnUnknownKey() {
    RoundKey key = RoundKey.of(RoundIds.unread(Observation.Cause.FAILED));

    assertThat(key.known()).isFalse();
  }

  @Test
  void idsNamingNothingGiveAnUnknownKey() {
    RoundKey key = RoundKey.of(new RoundIds.Read(List.of(), Optional.empty(), List.of()));

    assertThat(key.known()).isFalse();
  }

  @Test
  void anUnknownKeyIsNotTheSameAsItself() {
    RoundKey key = RoundKey.unknown();

    assertThat(key.sameAs(key)).isFalse();
  }

  @Test
  void idsReadTwiceInAnotherOrderAreTheSameKey() {
    RoundKey left =
        RoundKey.of(
            new RoundIds.Read(
                List.of(FIRST, SECOND),
                Optional.of(new HostId("c0ffee")),
                List.of(new HostId("j2"), new HostId("j1"))));
    RoundKey right =
        RoundKey.of(
            new RoundIds.Read(
                List.of(SECOND, FIRST),
                Optional.of(new HostId("c0ffee")),
                List.of(new HostId("j1"), new HostId("j2"))));

    assertThat(left.sameAs(right)).isTrue();
  }

  @Test
  void aNewHeadCommitIsAnotherKey() {
    RoundKey before =
        RoundKey.of(
            new RoundIds.Read(List.of(FIRST), Optional.of(new HostId("c0ffee")), List.of()));
    RoundKey after =
        RoundKey.of(
            new RoundIds.Read(List.of(FIRST), Optional.of(new HostId("beef01")), List.of()));

    assertThat(before.sameAs(after)).isFalse();
  }

  @Test
  void aFailingJobMakesTheKeyRedAndItsNotesAreTheThreadsNewest() {
    RoundKey key =
        RoundKey.of(
            new RoundIds.Read(List.of(SECOND, FIRST), Optional.empty(), List.of(new HostId("j1"))));

    assertThat(key.red()).isTrue();
    assertThat(key.noteIds()).containsExactly("101", "202");
  }

  @Test
  void storedBlankTextReadsAsUnknown() {
    assertThat(RoundKey.stored("").known()).isFalse();
  }

  @Test
  void aStoredKeyIsTheSameAsTheKeyItWasWrittenFrom() {
    RoundKey read =
        RoundKey.of(
            new RoundIds.Read(List.of(FIRST), Optional.of(new HostId("c0ffee")), List.of()));

    assertThat(RoundKey.stored(read.stored()).sameAs(read)).isTrue();
  }
}
