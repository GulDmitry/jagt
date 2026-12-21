package dev.jagt.orchestrator.adapter.herdr.host;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.terminal.WindowInput;
import dev.jagt.orchestrator.port.terminal.WindowScreen.WindowState;
import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class HerdrWindowInputTest {

  private final HerdrWorldModel world = new HerdrWorldModel();

  HerdrWindowInputTest() throws IOException {}

  @Test
  void typesTheLineAndPressesEnterInOneInput() {
    world.getHerdr().getLayout().withTab("ABC-1", true);

    boolean nudged = world.getInput().nudgeTaskWindow("jagt", "ABC-1", "continue");

    assertThat(nudged).isTrue();
    assertThat(world.getHerdr().getLayout().screenOf("ABC-1")).endsWith("continue<enter>");
  }

  @Test
  void refusesToNudgeWindowsTheSessionDoesNotHold() {
    assertThat(world.getInput().nudgeTaskWindow("jagt", "ABC-1", "continue")).isFalse();
  }

  @ParameterizedTest
  @EnumSource(WindowInput.Key.class)
  void pressesEveryKeyHumansCanPress(WindowInput.Key key) {
    world.getHerdr().getLayout().withTab("ABC-1", true);

    assertThat(world.getInput().pressTaskWindow("jagt", "ABC-1", key)).isTrue();
  }

  @Test
  void submitsWithEnter() {
    world.getHerdr().getLayout().withTab("ABC-1", true);

    world.getInput().submitTaskWindow("jagt", "ABC-1");

    assertThat(world.getHerdr().getLayout().screenOf("ABC-1")).endsWith("<enter>");
  }

  @Test
  void closesEveryWindowOfTheTaskAndCountsThem() {
    world
        .getHerdr()
        .getLayout()
        .withTab("ABC-1", true)
        .withTab("ABC-1", true)
        .withTab("ABC-2", true);

    assertThat(world.getTaskWindows().killTaskWindows("jagt", "ABC-1")).isEqualTo(2);
    assertThat(world.getScreen().taskWindowState("jagt", "ABC-2"))
        .isEqualTo(WindowState.AGENT_RUNNING);
  }

  @Test
  void refusesToPressInPanesThatClosedBetweenListingAndPressing() {
    world.getHerdr().getLayout().withTab("ABC-1", true);
    world.getHerdr().refusing("pane.send_keys", "pane_not_found");

    assertThat(world.getInput().pressTaskWindow("jagt", "ABC-1", WindowInput.Key.ENTER)).isFalse();
  }

  @Test
  void refusesToPressInWindowsTheSessionDoesNotHold() {
    assertThat(world.getInput().pressTaskWindow("jagt", "ABC-1", WindowInput.Key.ENTER)).isFalse();
  }

  @Test
  void reportsTheEnterSentWhereTheWindowIsThere() {
    world.getHerdr().getLayout().withTab("ABC-1", true);

    assertThat(world.getInput().submitTaskWindow("jagt", "ABC-1")).isTrue();
  }

  @Test
  void refusesToSubmitInWindowsTheSessionDoesNotHold() {
    assertThat(world.getInput().submitTaskWindow("jagt", "ABC-1")).isFalse();
  }

  @Test
  void countsNoWindowClosedWhereTheServerRefusesTheClose() {
    world.getHerdr().getLayout().withTab("ABC-1", true);
    world.getHerdr().refusing("tab.close", "internal_error");

    assertThat(world.getTaskWindows().killTaskWindows("jagt", "ABC-1")).isZero();
  }
}
