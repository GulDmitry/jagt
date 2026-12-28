package dev.jagt.orchestrator.adapter.herdr.host;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import java.io.IOException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class HerdrWindowScreenReadsTest {

  private final HerdrWorldModel world = new HerdrWorldModel();

  HerdrWindowScreenReadsTest() throws IOException {}

  @Test
  void readsTheTailTheAgentPrintedBeforeItExited() {
    world
        .getHerdr()
        .getLayout()
        .withTab("ABC-1", false)
        .showing("ABC-1", "one\ntwo\nthree\nfour\n[jagt] agent exited — window closes in 15s\n");

    assertThat(world.getScreen().exitTail("jagt", "ABC-1"))
        .isEqualTo(new Reading.Read<>("two\nthree\nfour"));
  }

  @Test
  void readsNoTailWhileTheAgentRuns() {
    world
        .getHerdr()
        .getLayout()
        .withTab("ABC-1", true)
        .showing("ABC-1", "one\n[jagt] agent exited\n");

    assertThat(world.getScreen().exitTail("jagt", "ABC-1")).isEqualTo(new Reading.Gone<>());
  }

  @Test
  void answersTheScreenWithItsStylingKept() {
    world.getHerdr().getLayout().withTab("ABC-1", true).showing("ABC-1", "\u001b[31mred\u001b[0m");

    assertThat(world.getScreen().screenOf("jagt", "ABC-1"))
        .isEqualTo(new Reading.Read<>("\u001b[31mred\u001b[0m"));
  }

  @Test
  void answersNoScreenForWindowsTheSessionDoesNotHold() {
    assertThat(world.getScreen().screenOf("jagt", "ABC-1")).isEqualTo(new Reading.Gone<>());
  }

  @Test
  void readsTheScreenStyledForTheHumanAndPlainForTheExitTail() {
    world
        .getHerdr()
        .getLayout()
        .withTab("ABC-1", false)
        .showing("ABC-1", "x\n[jagt] agent exited\n");

    world.getScreen().screenOf("jagt", "ABC-1");
    world.getScreen().exitTail("jagt", "ABC-1");

    assertThat(world.getHerdr().requests().stream().filter(r -> "pane.read".equals(r.method())))
        .extracting(r -> r.params().path("format").asString("") + r.params().path("strip_ansi"))
        .containsExactly("ansifalse", "texttrue", "texttrue");
  }

  @Test
  void answersNoScreenWhereThePaneClosedBetweenListingAndReading() {
    world.getHerdr().getLayout().withTab("ABC-1", true);
    world.getHerdr().refusing("pane.read", "pane_not_found");

    assertThat(world.getScreen().screenOf("jagt", "ABC-1")).isEqualTo(new Reading.Gone<>());
  }

  @Test
  void readsNoTailWhereThePaneClosedBetweenListingAndReading() {
    world.getHerdr().getLayout().withTab("ABC-1", false);
    world.getHerdr().refusing("pane.read", "pane_not_found");

    assertThat(world.getScreen().exitTail("jagt", "ABC-1")).isEqualTo(new Reading.Gone<>());
  }

  @Test
  @Tag("scenario:session-stream/a-window-cannot-be-read")
  void answersUnreadableRatherThanGoneWhereHerdrFailsReadingHeldPane() {
    world.getHerdr().getLayout().withTab("ABC-1", true);
    world.getHerdr().refusing("pane.read", "internal_error");

    assertThat(world.getScreen().screenOf("jagt", "ABC-1"))
        .isEqualTo(
            new Reading.Unreadable<>(
                Observation.Cause.FAILED,
                "herdr pane unreadable: internal_error: pane.read refused"));
  }
}
