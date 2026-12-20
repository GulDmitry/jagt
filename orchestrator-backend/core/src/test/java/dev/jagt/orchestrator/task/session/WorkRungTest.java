package dev.jagt.orchestrator.task.session;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.session.Session.StartRung;
import org.junit.jupiter.api.Test;

class WorkRungTest {

  @Test
  void keepsTheRungTheTaskStartedOnWhenItsSessionIsLifted() {
    Work started =
        Work.builder().repoRequest("proj").build().withFirstRung(new StartRung(0, "haiku"));

    Work lifted = started.withFirstRung(new StartRung(1, "sonnet"));

    assertThat(lifted.session().rung()).isEqualTo(new StartRung(0, "haiku"));
  }
}
