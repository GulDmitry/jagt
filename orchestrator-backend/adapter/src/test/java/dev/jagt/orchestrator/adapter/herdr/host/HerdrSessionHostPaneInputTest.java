package dev.jagt.orchestrator.adapter.herdr.host;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.terminal.WindowInput;
import dev.jagt.orchestrator.port.terminal.WindowScreen.WindowState;
import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class HerdrSessionHostPaneInputTest {

  private final FakeHerdrWorld world = new FakeHerdrWorld();

  HerdrSessionHostPaneInputTest() throws IOException {}

  @Test
  void typesTheLineAndPressesEnterInOneInput() {
    world.getHerdr().getLayout().withTab("ABC-1", true);

    boolean nudged = world.getHost().nudgeTaskWindow("jagt", "ABC-1", "continue");

    assertThat(nudged).isTrue();
    assertThat(world.getHerdr().getLayout().screenOf("ABC-1")).endsWith("continue<enter>");
  }

  @Test
  void refusesToNudgeWindowsTheSessionDoesNotHold() {
    assertThat(world.getHost().nudgeTaskWindow("jagt", "ABC-1", "continue")).isFalse();
  }

  @ParameterizedTest
  @EnumSource(WindowInput.Key.class)
  void pressesEveryKeyHumansCanPress(WindowInput.Key key) {
    world.getHerdr().getLayout().withTab("ABC-1", true);

    assertThat(world.getHost().pressTaskWindow("jagt", "ABC-1", key)).isTrue();
  }

  @Test
  void submitsWithEnter() {
    world.getHerdr().getLayout().withTab("ABC-1", true);

    world.getHost().submitTaskWindow("jagt", "ABC-1");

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

    assertThat(world.getHost().killTaskWindows("jagt", "ABC-1")).isEqualTo(2);
    assertThat(world.getHost().taskWindowState("jagt", "ABC-2"))
        .isEqualTo(WindowState.AGENT_RUNNING);
  }

  @Test
  void refusesToPressInPanesThatClosedBetweenListingAndPressing() {
    world.getHerdr().getLayout().withTab("ABC-1", true);
    world.getHerdr().refusing("pane.send_keys", "pane_not_found");

    assertThat(world.getHost().pressTaskWindow("jagt", "ABC-1", WindowInput.Key.ENTER)).isFalse();
  }

  @Test
  void refusesToPressInWindowsTheSessionDoesNotHold() {
    assertThat(world.getHost().pressTaskWindow("jagt", "ABC-1", WindowInput.Key.ENTER)).isFalse();
  }

  @Test
  void reportsTheEnterSentWhereTheWindowIsThere() {
    world.getHerdr().getLayout().withTab("ABC-1", true);

    assertThat(world.getHost().submitTaskWindow("jagt", "ABC-1")).isTrue();
  }

  @Test
  void refusesToSubmitInWindowsTheSessionDoesNotHold() {
    assertThat(world.getHost().submitTaskWindow("jagt", "ABC-1")).isFalse();
  }

  @Test
  void countsNoWindowClosedWhereTheServerRefusesTheClose() {
    world.getHerdr().getLayout().withTab("ABC-1", true);
    world.getHerdr().refusing("tab.close", "tab_not_found");

    assertThat(world.getHost().killTaskWindows("jagt", "ABC-1")).isZero();
  }
}
