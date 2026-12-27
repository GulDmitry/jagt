package dev.jagt.orchestrator.task.turn;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.turn.ToldOnce.Due;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class ToldOnceDeliveriesTest {

  @Test
  void keepsEachChannelsDeliveryApartFromTheOthers() {
    ToldOnce told =
        ToldOnce.none()
            .withDue("deployed", "desktop", "abc", 5L)
            .withDue("deployed", "chat", "abc", 6L);

    assertThat(told.withSettled("deployed", "desktop", "abc").due())
        .containsExactly(new Due("deployed", "chat", "abc", 6L));
  }

  @Test
  void recordsDeliveryFromTheMomentItIsDueUntilItsAnswerSettlesIt() {
    ToldOnce due = ToldOnce.none().withDue("deployed", "chat", "abc", 5L);

    assertThat(due.recorded("deployed", "chat", "abc")).isTrue();
    assertThat(due.withSettled("deployed", "chat", "abc").due()).isEmpty();
    assertThat(due.withSettled("deployed", "chat", "abc").recorded("deployed", "chat", "abc"))
        .isTrue();
  }

  @Test
  void leavesNewerStandingDueWhenOlderOneSettles() {
    ToldOnce due = ToldOnce.none().withDue("deployed", "chat", "new", 9L);

    assertThat(due.withSettled("deployed", "chat", "old").due())
        .containsExactly(new Due("deployed", "chat", "new", 9L));
  }

  @Test
  void recordsNoDeliveryForPointToldToEveryChannel() {
    ToldOnce told = ToldOnce.none().withPoint("deployed", "abc");

    assertThat(told.recorded("deployed", "chat", "abc")).isTrue();
    assertThat(told.recorded("deployed", "chat", "other")).isFalse();
    assertThat(told.due()).isEmpty();
  }

  @Test
  void listsNoDueDeliveryOfPointWithNoId() {
    ToldOnce told = ToldOnce.none().withDue("", "chat", "abc", 5L);

    assertThat(told.due()).isEmpty();
  }

  @Test
  void survivesWriteAndReadWithItsDueDeliveries() {
    JsonMapper mapper = new JsonMapper();
    ToldOnce told =
        ToldOnce.none()
            .withPoint("deployed", "abc")
            .withDue("deployed", "chat", "abc", 5L)
            .withDue("merged", "desktop", "def", 7L)
            .withSettled("merged", "desktop", "def");

    ToldOnce read = mapper.readValue(mapper.writeValueAsString(told), ToldOnce.class);

    assertThat(read).isEqualTo(told);
    assertThat(read.due()).containsExactly(new Due("deployed", "chat", "abc", 5L));
  }

  @Test
  void readsStateWrittenBeforeDeliveriesWereRecorded() {
    ToldOnce read =
        new JsonMapper().readValue("{\"points\":{\"deployed\":\"abc\"}}", ToldOnce.class);

    assertThat(read.due()).isEmpty();
    assertThat(read.saidPoint("deployed", "abc")).isTrue();
  }
}
