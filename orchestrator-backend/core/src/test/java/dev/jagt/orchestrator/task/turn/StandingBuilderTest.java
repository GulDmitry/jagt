package dev.jagt.orchestrator.task.turn;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskStatus;
import org.junit.jupiter.api.Test;

class StandingBuilderTest {

  @Test
  void startsNewWithPlainReportAndNoStepsWhereNothingIsGiven() {
    Standing standing = Standing.builder().build();

    assertThat(standing.status()).isEqualTo(TaskStatus.NEW);
    assertThat(standing.report()).isEqualTo(AgentReport.PLAIN);
    assertThat(standing.history()).isEmpty();
    assertThat(standing.beats()).isEmpty();
  }

  @Test
  void keepsEveryFieldWhereToBuilderChangesNone() {
    Standing standing =
        Standing.builder().status(TaskStatus.VERIFYING).lastActiveAt(7).message("go").build();

    assertThat(standing.toBuilder().build()).isEqualTo(standing);
  }
}
