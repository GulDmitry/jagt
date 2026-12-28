package dev.jagt.orchestrator.adapter.herdr.host;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.task.observe.Reading;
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
    List<Reading<Long>> seen = new ArrayList<>();

    seen.add(world.getScreen().lastWindowActivityMillis("jagt", "ABC-1"));
    seen.add(world.getScreen().lastWindowActivityMillis("jagt", "ABC-1"));
    world.getHerdr().getLayout().showing("ABC-1", "second");
    seen.add(world.getScreen().lastWindowActivityMillis("jagt", "ABC-1"));

    assertThat(seen)
        .containsExactly(
            new Reading.Read<>(1000L), new Reading.Read<>(1000L), new Reading.Read<>(2000L));
  }

  @Test
  void reportsGoneForWindowsTheSessionDoesNotHold() {
    assertThat(world.getScreen().lastWindowActivityMillis("jagt", "ABC-1"))
        .isEqualTo(new Reading.Gone<>());
  }

  @Test
  void reportsGoneWhereThePaneClosedBetweenListingAndReading() {
    world.getHerdr().getLayout().withTab("ABC-1", true);
    world.getHerdr().refusing("pane.read", "pane_not_found");

    assertThat(world.getScreen().lastWindowActivityMillis("jagt", "ABC-1"))
        .isEqualTo(new Reading.Gone<>());
  }

  @Test
  void countsActivityAnewForTaskWindowReopenedAfterItWasKilled() {
    when(world.getClock().millis()).thenReturn(1000L, 2000L);
    world.getHerdr().getLayout().withTab("ABC-1", true).showing("ABC-1", "same");
    world.getScreen().lastWindowActivityMillis("jagt", "ABC-1");
    world.getTaskWindows().killTaskWindows("jagt", "ABC-1");
    world.getHerdr().getLayout().withTab("ABC-1", true).showing("ABC-1", "same");

    assertThat(world.getScreen().lastWindowActivityMillis("jagt", "ABC-1"))
        .isEqualTo(new Reading.Read<>(2000L));
  }
}
