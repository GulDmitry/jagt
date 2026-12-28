package dev.jagt.orchestrator.adapter.herdr.host;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.adapter.herdr.events.HerdrServerUp;
import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.port.agent.Rung;
import java.io.IOException;
import java.nio.file.Path;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class HerdrSessionsServerUpTest {

  private final HerdrWorldModel world = new HerdrWorldModel();

  HerdrSessionsServerUpTest() throws IOException {}

  @Test
  @Tag("scenario:session-host/the-event-stream-is-lost")
  void announcesTheSessionServerUpWhenWindowOpens() {
    world
        .getTaskWindows()
        .openTaskWindow(
            "jagt", "agents", "ABC-1", null, Path.of("/tmp"), LaunchMode.WORK, Rung.none());

    assertThat(world.getPublished()).containsExactly(new HerdrServerUp("jagt"));
  }
}
