package dev.jagt.orchestrator.adapter.herdr.host;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class HerdrNudgesTest {

  private final HerdrWorldModel world = new HerdrWorldModel();

  HerdrNudgesTest() throws IOException {}

  @Test
  @Tag("scenario:session-host/a-nudge-goes-through-the-agent-prompt")
  void promptsTheAgentWithTheWaitForItsTurn() {
    world.getHerdr().getLayout().withTab("ABC-1", true);

    boolean nudged = world.getInput().nudgeTaskWindow("jagt", "ABC-1", "continue");

    assertThat(nudged).isTrue();
    assertThat(world.getHerdr().getLayout().screenOf("ABC-1")).endsWith("continue<enter>");
    assertThat(world.getHerdr().requests())
        .filteredOn(request -> "agent.prompt".equals(request.method()))
        .singleElement()
        .satisfies(request -> {
          assertThat(request.params().path("wait").path("until").get(0).asString())
              .isEqualTo("done");
          assertThat(request.params().path("wait").path("timeout_ms").asLong()).isEqualTo(10_000);
        });
  }

  @Test
  @Tag("scenario:session-host/a-nudge-goes-through-the-agent-prompt")
  void reportsTheNudgeFailedWhereTheAgentIsBlocked() {
    world.getHerdr().getLayout().withTab("ABC-1", true);
    world.getHerdr().refusing("agent.prompt", "agent_blocked");

    boolean nudged = world.getInput().nudgeTaskWindow("jagt", "ABC-1", "continue");

    assertThat(nudged).isFalse();
    assertThat(world.getHerdr().getLayout().screenOf("ABC-1")).doesNotContain("continue");
  }

  @Test
  @Tag("scenario:session-host/a-nudge-goes-through-the-agent-prompt")
  void countsTheNudgeSentWhereTheWaitRanOutAfterTheSubmit() {
    world.getHerdr().getLayout().withTab("ABC-1", true);
    world.getHerdr().refusing("agent.prompt", "timeout");

    assertThat(world.getInput().nudgeTaskWindow("jagt", "ABC-1", "continue")).isTrue();
  }

  @Test
  @Tag("scenario:session-host/a-nudge-goes-through-the-agent-prompt")
  void listsTheWindowsAgainAfterNudgeWithinOneTick() {
    world.getHerdr().getLayout().withTab("ABC-1", true);

    world.listsWindowsAroundNudge();

    assertThat(world.getHerdr().requests())
        .filteredOn(request -> "workspace.list".equals(request.method()))
        .hasSize(2);
  }

  @Test
  @Tag("scenario:session-host/a-nudge-goes-through-the-agent-prompt")
  void keepsTheWindowsOfTheTickWhereTheNudgeWasNotSent() {
    world.getHerdr().getLayout().withTab("ABC-1", true);
    world.getHerdr().refusing("agent.prompt", "agent_blocked");

    world.listsWindowsAroundNudge();

    assertThat(world.getHerdr().requests())
        .filteredOn(request -> "workspace.list".equals(request.method()))
        .hasSize(1);
  }

  @Test
  @Tag("scenario:session-host/a-nudge-goes-through-the-agent-prompt")
  void typesTheLineAndPressesEnterWhereHerdrKnowsNoAgentInThePane() {
    world.getHerdr().getLayout().withTab("ABC-1", false);

    boolean nudged = world.getInput().nudgeTaskWindow("jagt", "ABC-1", "continue");

    assertThat(nudged).isTrue();
    assertThat(world.getHerdr().getLayout().screenOf("ABC-1")).endsWith("continue<enter>");
  }
}
