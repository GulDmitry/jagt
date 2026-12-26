package dev.jagt.orchestrator.adapter.herdr.host;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.port.agent.Rung;
import dev.jagt.orchestrator.port.terminal.WindowInput;
import dev.jagt.orchestrator.port.terminal.WindowsUnreadable;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import java.io.IOException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class HerdrSessionsUnreadableTest {

  private final HerdrWorldModel world = new HerdrWorldModel();

  HerdrSessionsUnreadableTest() throws IOException {}

  @Test
  void decidesNothingWhereTheWindowsCannotBeListed() {
    world.getHerdr().getLayout().withTab("ABC-1", true);
    world.getHerdr().refusing("tab.list", "internal_error");

    assertThatThrownBy(() -> world.getScreen().taskWindowState("jagt", "ABC-1"))
        .isInstanceOf(WindowsUnreadable.class);
  }

  @Test
  void opensNoWindowWhereTheWindowsCannotBeListed() {
    world.getHerdr().getLayout().withTab("ABC-1", true);
    world.getHerdr().refusing("tab.list", "internal_error");

    assertThatThrownBy(() ->
            world
                .getTaskWindows()
                .openTaskWindow(
                    "jagt", "agents", "ABC-1", null, Path.of("/tmp"), LaunchMode.WORK, Rung.none()))
        .isInstanceOf(WindowsUnreadable.class);
    assertThat(world.getHerdr().requests().stream().filter(r -> "tab.create".equals(r.method())))
        .isEmpty();
  }

  @Test
  void decidesNothingWhereThePaneProcessesCannotBeRead() {
    world.getHerdr().getLayout().withTab("ABC-1", true);
    world.getHerdr().refusing("pane.process_info", "internal_error");

    assertThatThrownBy(() -> world.getScreen().taskWindowState("jagt", "ABC-1"))
        .isInstanceOf(WindowsUnreadable.class);
  }

  @Test
  void decidesNothingWhereTheServerDiesBetweenListingAndReading() {
    world.getHerdr().getLayout().withTab("ABC-1", true);
    world.getHerdr().downAfter("tab.list");

    assertThatThrownBy(() -> world.getScreen().taskWindowState("jagt", "ABC-1"))
        .isInstanceOf(WindowsUnreadable.class);
  }

  @Test
  void readsNoTailWhereTheScreenCannotBeRead() {
    world.getHerdr().getLayout().withTab("ABC-1", false);
    world.getHerdr().refusing("pane.read", "internal_error");

    assertThat(world.getScreen().exitTail("jagt", "ABC-1"))
        .isEqualTo(new Reading.Unreadable<>(Observation.Cause.FAILED));
  }

  @Test
  void pressesNoKeyWhereTheServerRefusesIt() {
    world.getHerdr().getLayout().withTab("ABC-1", true);
    world.getHerdr().refusing("pane.send_keys", "internal_error");

    assertThatThrownBy(
            () -> world.getInput().pressTaskWindow("jagt", "ABC-1", WindowInput.Key.ENTER))
        .isInstanceOf(WindowsUnreadable.class);
  }

  @Test
  void countsNoActivityWhereTheScreenCannotBeRead() {
    world.getHerdr().getLayout().withTab("ABC-1", true);
    world.getHerdr().refusing("pane.read", "internal_error");

    assertThatThrownBy(() -> world.getScreen().lastWindowActivityMillis("jagt", "ABC-1"))
        .isInstanceOf(WindowsUnreadable.class);
  }

  @Test
  void listsOnceForEveryTaskOfTickWhereTheListingFails() {
    world.getHerdr().getLayout().withTab("ABC-1", true).withTab("ABC-2", true);
    world.getHerdr().refusing("tab.list", "internal_error");

    world
        .getReads()
        .once(() -> {
          assertThatThrownBy(() -> world.getScreen().taskWindowState("jagt", "ABC-1"))
              .isInstanceOf(WindowsUnreadable.class);
          assertThatThrownBy(() -> world.getScreen().taskWindowState("jagt", "ABC-2"))
              .isInstanceOf(WindowsUnreadable.class);
        });

    assertThat(world.getHerdr().requests().stream().filter(r -> "tab.list".equals(r.method())))
        .hasSize(1);
  }
}
