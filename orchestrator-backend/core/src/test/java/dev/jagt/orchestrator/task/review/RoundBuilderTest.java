package dev.jagt.orchestrator.task.review;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class RoundBuilderTest {

  @Test
  void keepsEveryFieldWhereToBuilderChangesNone() {
    Round round =
        Round.builder()
            .mrCreatedAt(1)
            .requestOpenedAt(2)
            .lastPolledAt(3)
            .autoReview(true)
            .approved(false)
            .build();

    assertThat(round.toBuilder().build()).isEqualTo(round);
  }
}
