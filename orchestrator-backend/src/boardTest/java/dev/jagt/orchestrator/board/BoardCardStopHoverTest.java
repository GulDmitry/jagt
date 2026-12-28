package dev.jagt.orchestrator.board;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static dev.jagt.orchestrator.board.TestShipsStoppedTaskBuilder.stoppedOnShips;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.StopTriage;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BoardCardStopHoverTest extends BoardPageContext {

  @Autowired
  BoardCardStopHoverTest(FakeBreakableJob breakable, StateService state) {
    super(breakable, state);
  }

  @Test
  void cardsHoverSaysWhatTheSessionJudgedOnEachSwitch() {
    getState()
        .putTask(
            "ABC-1",
            alphaTask("ABC-1", TaskStatus.IN_PROGRESS)
                .ticket(tb -> tb.title("Widget layout is off"))
                .gate(gb -> gb.switches(java.util.Map.of("visualize", "no — config-only change")))
                .build());
    openBoard();

    assertThat(getPage().locator("article .title"))
        .hasAttribute(
            "data-tip", "visualize: no — config-only change\nYou keep: scope, plan, replan");
  }

  @Test
  void stoppedCardAsksToLiftTheStopWithItsReasonAndHoldsTheEvidenceInTheSameHover() {
    getState()
        .putTask(
            "ABC-42",
            stoppedOnShips(
                    alphaTask("ABC-42", TaskStatus.CI_POLLING)
                        .repos(List.of(alphaRepo("ABC-42").withMrUrl("https://host.example/mr/7")))
                        .ticket(tb -> tb.alias("a1")))
                .build());

    openLiveBoard();

    assertThat(getPage().locator("article .badge"))
        .hasText("lift the stop — ships with no new note");
    assertThat(getPage().locator("article .badge"))
        .hasAttribute(
            "data-tip",
            Pattern.compile(
                "a ship asked past 3 without a new note\\n"
                    + "Check a new note or commit waits to ship; if one does, report a jagt"
                    + " defect\\n"
                    + "stopped 14 Nov 2023, 22:13 UTC"));
  }

  @Test
  void triagedStopCarriesItsReadAsTheLastLineOfTheHover() {
    getState()
        .putTask(
            "ABC-42",
            stoppedOnShips(
                    alphaTask("ABC-42", TaskStatus.CI_POLLING)
                        .repos(List.of(alphaRepo("ABC-42").withMrUrl("https://host.example/mr/7")))
                        .ticket(tb -> tb.alias("a1")))
                .buildReadAs(
                    new StopTriage(
                        StopTriage.Who.JAGT,
                        "ships counted past a merge",
                        "H",
                        StopTriage.Lift.SAFE,
                        "request merged",
                        "")));

    openBoard();

    assertThat(getPage().locator("article .badge"))
        .hasAttribute(
            "data-tip",
            Pattern.compile(
                "stopped 14 Nov 2023, 22:13 UTC\\n"
                    + "triage reads: jagt — ships counted past a merge \\(H\\), lift looks"
                    + " safe"));
  }
}
