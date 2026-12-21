package dev.jagt.orchestrator.adapter.herdr.host;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Level;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.io.IOException;
import org.junit.jupiter.api.Test;

class HerdrWindowsCloseTest {

  private final HerdrWorldModel world = new HerdrWorldModel();

  HerdrWindowsCloseTest() throws IOException {}

  @Test
  void countsAnAlreadyGoneTabAsClosedWithNoWarning() {
    world.getHerdr().getLayout().withTab("ABC-1", true);
    world.getHerdr().refusing("tab.close", "tab_not_found");

    try (FakeLogCapture log = new FakeLogCapture(HerdrWindows.class)) {
      assertThat(world.getTaskWindows().killTaskWindows("jagt", "ABC-1")).isEqualTo(1);
      assertThat(world.getHerdr().requests())
          .anyMatch(request -> "tab.close".equals(request.method()));
      assertThat(log.events())
          .noneMatch(event ->
              "herdr tab close failed".equals(event.getMessage())
                  && event.getLevel().isGreaterOrEqual(Level.WARN));
    }
  }
}
