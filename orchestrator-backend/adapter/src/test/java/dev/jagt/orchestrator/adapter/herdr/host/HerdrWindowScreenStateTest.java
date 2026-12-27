package dev.jagt.orchestrator.adapter.herdr.host;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.terminal.WindowScreen.WindowState;
import dev.jagt.orchestrator.task.observe.Reading;
import java.io.IOException;
import org.junit.jupiter.api.Test;

class HerdrWindowScreenStateTest {

  private final HerdrWorldModel world = new HerdrWorldModel();

  HerdrWindowScreenStateTest() throws IOException {}

  @Test
  void reportsMissingWhereNoServerListensAtAll() {
    world.getHerdr().down();

    assertThat(world.getScreen().taskWindowState("jagt", "ABC-1")).isEqualTo(new Reading.Gone<>());
  }

  @Test
  void reportsMissingWhereTheSessionHoldsNoSuchWindow() {
    world.getHerdr().getLayout().withTab("ABC-2", true);

    assertThat(world.getScreen().taskWindowState("jagt", "ABC-1")).isEqualTo(new Reading.Gone<>());
  }

  @Test
  void reportsTheAgentRunningWhileItsTypedLineIsAboutToRun() {
    world.getHerdr().getLayout().withTypedLineNotYetRun("ABC-1");

    assertThat(world.getScreen().taskWindowState("jagt", "ABC-1"))
        .isEqualTo(new Reading.Read<>(WindowState.AGENT_RUNNING));
  }

  @Test
  void reportsDeadShellOnceTheAgentIsGone() {
    world.getHerdr().getLayout().withTab("ABC-1", false);

    assertThat(world.getScreen().taskWindowState("jagt", "ABC-1"))
        .isEqualTo(new Reading.Read<>(WindowState.DEAD_SHELL));
  }

  @Test
  void reportsMissingWhereThePaneClosedBetweenListingAndReading() {
    world.getHerdr().getLayout().withTab("ABC-1", true);
    world.getHerdr().refusing("pane.process_info", "pane_not_found");

    assertThat(world.getScreen().taskWindowState("jagt", "ABC-1")).isEqualTo(new Reading.Gone<>());
  }

  @Test
  void reportsTheAgentRunningWhereTheShellHasNotEchoedItsLineYet() {
    when(world.getClock().millis()).thenReturn(1000L);
    world.getHerdr().getLayout().getSlowShell().set(true);

    world.opensTaskWindow("ABC-1");

    assertThat(world.getScreen().taskWindowState("jagt", "ABC-1"))
        .isEqualTo(new Reading.Read<>(WindowState.AGENT_RUNNING));
  }

  @Test
  void reportsTheAgentRunningOnceTheShellEchoedItsLine() {
    when(world.getClock().millis()).thenReturn(1000L);
    world.getHerdr().getLayout().getSlowShell().set(true);
    world.opensTaskWindow("ABC-1");

    world.getHerdr().getLayout().shellEchoes();

    assertThat(world.getScreen().taskWindowState("jagt", "ABC-1"))
        .isEqualTo(new Reading.Read<>(WindowState.AGENT_RUNNING));
  }

  @Test
  void reportsDeadShellWhereTheShellNeverEchoedItsLineWithinTheStartWindow() {
    when(world.getClock().millis()).thenReturn(1000L, 61_000L);
    world.getHerdr().getLayout().getSlowShell().set(true);
    world.opensTaskWindow("ABC-1");

    assertThat(world.getScreen().taskWindowState("jagt", "ABC-1"))
        .isEqualTo(new Reading.Read<>(WindowState.DEAD_SHELL));
  }
}
