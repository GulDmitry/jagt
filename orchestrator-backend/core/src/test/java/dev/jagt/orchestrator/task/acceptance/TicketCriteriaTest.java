package dev.jagt.orchestrator.task.acceptance;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TicketCriteriaTest {

  @Test
  void countsTheItemsUnderTheCriteriaHeading() {
    String ticket =
        "## Description\n- a note\n## Acceptance criteria\n- [ ] it greets\n- it leaves\n1. it"
            + " waits\n## Notes\n- other\n";

    assertThat(TicketCriteria.count(ticket)).isEqualTo(3);
  }

  @Test
  void countsEachCriterionOnceWhereOneHoldsIndentedSubBullet() {
    String ticket = "## Acceptance criteria\n- it greets\n  - in German\n- it leaves\n";

    assertThat(TicketCriteria.count(ticket)).isEqualTo(2);
  }

  @Test
  void countsNoneWhereTheTicketHasNoSuchHeading() {
    assertThat(TicketCriteria.count("## Description\n- a note\n")).isZero();
  }
}
