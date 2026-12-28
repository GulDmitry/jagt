package technical.maintainability.testability;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class SessionRulesFitnessTest {

  @Test
  @Tag("scenario:judgement-resilience/a-role-line-states-an-outcome-with-no-field-of-its-reply")
  void passesLineNamingOneComponentOfTheReport() {
    List<String> lines = List.of("Never report `noPlan` with a plan in hand.");

    Set<String> named = RoleRulesFitness.namesOf(SessionRulesFitness.REPLY);

    assertThat(MasterRulesFitness.unruled("brief", lines, named)).isEmpty();
  }

  @Test
  @Tag("scenario:judgement-resilience/a-role-line-states-an-outcome-with-no-field-of-its-reply")
  void countsLineNamingOnlyOneStatus() {
    List<String> lines = List.of("Never report `REVIEW_PENDING` before the commit.");

    Set<String> named = RoleRulesFitness.namesOf(SessionRulesFitness.REPLY);

    assertThat(MasterRulesFitness.unruled("brief", lines, named)).hasSize(1);
  }
}
