package dev.jagt.orchestrator.adapter.herdr.host;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.port.agent.Rung;
import dev.jagt.orchestrator.port.terminal.WindowScreen.WindowState;
import dev.jagt.orchestrator.task.observe.Reading;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class HerdrWindowScreenTickTest {

  private final HerdrWorldModel world = new HerdrWorldModel();

  HerdrWindowScreenTickTest() throws IOException {}

  @Test
  void listsTheSessionOnceForEveryTaskOfTick() {
    world
        .getHerdr()
        .getLayout()
        .withTab("ABC-1", true)
        .withTab("ABC-2", true)
        .withTab("ABC-3", true);
    List<Reading<WindowState>> states = new ArrayList<>();

    world
        .getReads()
        .once(() -> {
          states.add(world.getScreen().taskWindowState("jagt", "ABC-1"));
          states.add(world.getScreen().taskWindowState("jagt", "ABC-2"));
          states.add(world.getScreen().taskWindowState("jagt", "ABC-3"));
        });

    assertThat(states).containsOnly(new Reading.Read<>(WindowState.AGENT_RUNNING));
    assertThat(world.getHerdr().requests().stream().filter(r -> "tab.list".equals(r.method())))
        .hasSize(1);
  }

  @Test
  void listsAgainWhereWindowsChangedWithinTheTick() {
    world.getHerdr().getLayout().withTab("ABC-1", true);

    world
        .getReads()
        .once(() -> {
          world.getScreen().taskWindowState("jagt", "ABC-1");
          world.getInput().submitTaskWindow("jagt", "ABC-1");
          world.getScreen().taskWindowState("jagt", "ABC-1");
        });

    assertThat(world.getHerdr().requests().stream().filter(r -> "tab.list".equals(r.method())))
        .hasSize(2);
  }

  @Test
  void listsAgainOnceWindowsAreClosedWithinTheTick() {
    world.getHerdr().getLayout().withTab("ABC-1", true);
    List<Reading<WindowState>> states = new ArrayList<>();

    world
        .getReads()
        .once(() -> {
          states.add(world.getScreen().taskWindowState("jagt", "ABC-1"));
          world.getTaskWindows().killTaskWindows("jagt", "ABC-1");
          states.add(world.getScreen().taskWindowState("jagt", "ABC-1"));
        });

    assertThat(states)
        .containsExactly(new Reading.Read<>(WindowState.AGENT_RUNNING), new Reading.Gone<>());
  }

  @Test
  void listsAgainOnceWindowsAreOpenedWithinTheTick() {
    List<Reading<WindowState>> states = new ArrayList<>();

    world
        .getReads()
        .once(() -> {
          states.add(world.getScreen().taskWindowState("jagt", "ABC-1"));
          world
              .getTaskWindows()
              .openTaskWindow(
                  "jagt", "agents", "ABC-1", null, Path.of("/tmp"), LaunchMode.WORK, Rung.none());
          states.add(world.getScreen().taskWindowState("jagt", "ABC-1"));
        });

    assertThat(states)
        .containsExactly(new Reading.Gone<>(), new Reading.Read<>(WindowState.AGENT_RUNNING));
  }

  @Test
  void runsNestedTicksInTheOuterOne() {
    List<String> ran = new ArrayList<>();

    world.getReads().once(() -> world.getReads().once(() -> ran.add("inner")));

    assertThat(ran).containsExactly("inner");
  }
}
