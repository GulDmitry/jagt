package dev.jagt.orchestrator.task.session;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class WorkBuilderTest {

  @Test
  void startsWithTheDefaultSessionWhereNoneIsGiven() {
    Work work = Work.builder().repoRequest("proj").build();

    assertThat(work.session()).isEqualTo(Session.defaults());
    assertThat(work.toBuilder().build()).isEqualTo(work);
  }
}
