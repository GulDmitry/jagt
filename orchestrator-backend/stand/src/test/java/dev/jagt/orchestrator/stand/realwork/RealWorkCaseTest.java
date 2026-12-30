package dev.jagt.orchestrator.stand.realwork;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.stand.realwork.RealWorkCase.Arrival;
import dev.jagt.orchestrator.stand.realwork.RealWorkCase.Expectation;
import dev.jagt.orchestrator.stand.realwork.RealWorkCase.Host;
import dev.jagt.orchestrator.stand.realwork.RealWorkCase.Track;
import java.util.List;
import org.junit.jupiter.api.Test;

class RealWorkCaseTest {

  @Test
  void aTicketOpensTaskWhenTheCaseHasProject() {
    RealWorkCase work =
        new RealWorkCase(
            "A1",
            "Kin",
            Track.BOTH,
            List.of(ExampleProject.SHELF_API),
            new Arrival(List.of("ABC-42"), "", ""),
            new Expectation("m", "", "e", "", ""),
            Host.COMMAND,
            List.of());

    assertThat(work.opensTask()).isTrue();
  }

  @Test
  void ticketOpensNoTaskWhenTheCaseHasNoProject() {
    RealWorkCase work =
        new RealWorkCase(
            "U3",
            "Kin",
            Track.BOTH,
            List.of(),
            new Arrival(List.of("ABC-42"), "", ""),
            new Expectation("m", "", "e", "", ""),
            Host.COMMAND,
            List.of());

    assertThat(work.opensTask()).isFalse();
  }

  @Test
  void anEventAloneOpensNoTask() {
    RealWorkCase work =
        new RealWorkCase(
            "H2",
            "Kin",
            Track.BOTH,
            List.of(ExampleProject.SHELF_API),
            new Arrival(List.of(), "", "CI_INFRA=1"),
            new Expectation("m", "", "e", "", ""),
            Host.COMMAND,
            List.of());

    assertThat(work.opensTask()).isFalse();
  }
}
