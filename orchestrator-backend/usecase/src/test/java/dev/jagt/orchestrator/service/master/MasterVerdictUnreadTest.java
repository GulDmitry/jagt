package dev.jagt.orchestrator.service.master;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.assistant.RoundReviewer.Judgement;
import java.util.List;
import org.junit.jupiter.api.Test;

class MasterVerdictUnreadTest {

  @Test
  void isUnreadNotAQuestionWhereTheOnlyRoleCouldNotReadTheRound() {
    StoredReview review =
        new StoredReview(
            1, "", "", "", List.of(new RoleRead("planner", Judgement.failed("no answer"))));

    MasterVerdict verdict = MasterVerdict.of(review);

    assertThat(verdict.kind()).isEqualTo(ReviewKind.UNREAD);
    assertThat(verdict.question()).isEqualTo("The planner could not read the round: no answer");
  }
}
