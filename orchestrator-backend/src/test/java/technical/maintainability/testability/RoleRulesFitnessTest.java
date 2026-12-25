package technical.maintainability.testability;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.assistant.RoundReviewer.Premise;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class RoleRulesFitnessTest {

  @Test
  @Tag("scenario:judgement-resilience/a-role-line-states-an-outcome-with-no-field-of-its-reply")
  void namesEveryComponentOfRecordReply() {
    assertThat(RoleRulesFitness.namesOf(List.of(Premise.class)))
        .containsExactlyInAnyOrder("claim", "provenBy");
  }

  @Test
  @Tag("scenario:judgement-resilience/a-role-line-states-an-outcome-with-no-field-of-its-reply")
  void namesEveryConstantOfAnEnumReplyAsWrittenAndAsWireWord() {
    assertThat(RoleRulesFitness.namesOf(List.of(AgentReport.class)))
        .contains("NO_CHANGES", "no_changes", "QUESTION", "question");
  }
}
