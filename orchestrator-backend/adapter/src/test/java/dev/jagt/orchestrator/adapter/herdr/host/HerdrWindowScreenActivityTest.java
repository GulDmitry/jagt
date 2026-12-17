package dev.jagt.orchestrator.adapter.herdr.host;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class HerdrWindowScreenActivityTest {

  private final HerdrWorldModel world = new HerdrWorldModel();

  HerdrWindowScreenActivityTest() throws IOException {}

  @Test
  void countsActivityFromTheMomentTheScreenLastChanged() {
    world.getHerdr().getLayout().withTab("ABC-1", true).showing("ABC-1", "first");
    when(world.getClock().millis()).thenReturn(1000L, 2000L, 3000L);
    List<Long> seen = new ArrayList<>();

    seen.add(world.getScreen().lastWindowActivityMillis("jagt", "ABC-1"));
    seen.add(world.getScreen().lastWindowActivityMillis("jagt", "ABC-1"));
    world.getHerdr().getLayout().showing("ABC-1", "second");
    seen.add(world.getScreen().lastWindowActivityMillis("jagt", "ABC-1"));

    assertThat(seen).containsExactly(1000L, 1000L, 2000L);
  }

  @Test
  void reportsNoActivityForWindowsTheSessionDoesNotHold() {
    assertThat(world.getScreen().lastWindowActivityMillis("jagt", "ABC-1")).isZero();
  }

  @Test
  void reportsNoActivityWhereThePaneClosedBetweenListingAndReading() {
    world.getHerdr().getLayout().withTab("ABC-1", true);
    world.getHerdr().refusing("pane.read", "pane_not_found");

    assertThat(world.getScreen().lastWindowActivityMillis("jagt", "ABC-1")).isZero();
  }

  @Test
  void countsActivityAnewForTaskWindowReopenedAfterItWasKilled() {
    when(world.getClock().millis()).thenReturn(1000L, 2000L);
    world.getHerdr().getLayout().withTab("ABC-1", true).showing("ABC-1", "same");
    world.getScreen().lastWindowActivityMillis("jagt", "ABC-1");
    world.getTaskWindows().killTaskWindows("jagt", "ABC-1");
    world.getHerdr().getLayout().withTab("ABC-1", true).showing("ABC-1", "same");

    assertThat(world.getScreen().lastWindowActivityMillis("jagt", "ABC-1")).isEqualTo(2000L);
  }
}
