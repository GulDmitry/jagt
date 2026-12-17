package dev.jagt.orchestrator.adapter.agent;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.agent.LaunchMode;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class StubLaunchTest {

  @Test
  void launchesAnImmediatelyExitingCommandWhereNoScriptIsGiven() {
    var launch = new StubLaunch(StubAgentProperties.defaults());

    assertThat(launch.launchCommand(Path.of("/w/task"), LaunchMode.WORK)).isEqualTo("true");
  }

  @Test
  void launchesTheScriptWithTheWorktreeQuoted() {
    var launch = new StubLaunch(new StubAgentProperties("/s/it's.sh"));

    assertThat(launch.launchCommand(Path.of("/w/task"), LaunchMode.WORK))
        .isEqualTo("'/s/it'\\''s.sh' '/w/task'");
  }

  @Test
  void appendsPlanToTheScriptInPlanMode() {
    var launch = new StubLaunch(new StubAgentProperties("/s/run.sh"));

    assertThat(launch.launchCommand(Path.of("/w/task"), LaunchMode.PLAN))
        .isEqualTo("'/s/run.sh' '/w/task' plan");
  }
}
