package dev.jagt.orchestrator.adapter.herdr.host;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.session.Session;
import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("scenario:session-host/a-long-command")
class HerdrWindowScreenCommandTest {

  private final HerdrWorldModel world = new HerdrWorldModel();

  HerdrWindowScreenCommandTest() throws IOException {}

  @Test
  void namesTheCommandRunningUnderTheAgentOfTheTasksPane() throws Exception {
    Process agent = new ProcessBuilder("sh", "-c", "sleep 30; echo done").start();
    try {
      await().until(() -> agent.descendants().findAny().isPresent());
      world.getHerdr().getLayout().withTab("ABC-1", true).getAgentPid().set(agent.pid());
      long since = agent.info().startInstant().orElseThrow().toEpochMilli();

      Reading<Session.Command> command = world.getScreen().agentCommand("jagt", "ABC-1", since);

      assertThat(command)
          .isInstanceOfSatisfying(
              Reading.Read.class,
              read -> assertThat(((Session.Command) read.value()).executable()).isEqualTo("sleep"));
    } finally {
      List<ProcessHandle> kids = agent.descendants().toList();
      agent.destroyForcibly();
      kids.forEach(ProcessHandle::destroyForcibly);
      agent.waitFor();
      kids.forEach(kid -> kid.onExit().join());
    }
  }

  @Test
  void readsNoCommandWhereTheSessionHoldsNoPaneOfTheTask() {
    assertThat(world.getScreen().agentCommand("jagt", "ABC-1", 1)).isEqualTo(new Reading.Gone<>());
  }
}
