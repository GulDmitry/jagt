package technical.maintainability.testability;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class SessionRulesFitnessTest {

  @Test
  @Tag("scenario:judgement-resilience/a-role-line-states-an-outcome-with-no-field-of-its-reply")
  void namesComponentsOfTheReportAndItsStatuses() {
    assertThat(RoleRulesFitness.namesOf(SessionRulesFitness.REPLY))
        .contains("noPlan", "needsProject", "unverified", "REVIEW_PENDING");
  }
}
