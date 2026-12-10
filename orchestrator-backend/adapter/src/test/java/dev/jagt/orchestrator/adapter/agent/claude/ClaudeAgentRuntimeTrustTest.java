package dev.jagt.orchestrator.adapter.agent.claude;

import static dev.jagt.orchestrator.adapter.agent.claude.TestClaudeRuntimeBuilder.claudeRuntime;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.adapter.agent.hook.ClaudeSettingsJson;
import dev.jagt.orchestrator.adapter.agent.trust.ClaudeTrust;
import dev.jagt.orchestrator.port.agent.AgentWorktree;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

class ClaudeAgentRuntimeTrustTest {

  @Test
  void trustsProvisionedWorktreeSoNoDialogStopsTheSessionAndForgetsItOnceRetired(@TempDir Path root)
      throws Exception {
    Path worktree = Files.createDirectories(root.resolve("ABC-7-proj"));
    var runtime = claudeRuntime().build(new FakeClock());
    String key = worktree.toRealPath().toString();

    runtime.provisioning().provisionWorktree(AgentWorktree.of(worktree, root));
    boolean trusted =
        new JsonMapper()
            .readTree(Files.readString(ClaudeTrust.configFile(FakeHost.machine())))
            .path("projects")
            .path(key)
            .path("hasTrustDialogAccepted")
            .asBoolean(false);
    runtime.provisioning().retireWorktree(worktree);
    boolean remembered =
        new JsonMapper()
            .readTree(Files.readString(ClaudeTrust.configFile(FakeHost.machine())))
            .path("projects")
            .has(key);

    assertThat(trusted).isTrue();
    assertThat(remembered).isFalse();
  }

  @Test
  void trustsTheWorktreeAgainAtLaunchWhenAnotherWriterDroppedTheFlagSinceProvisioning(
      @TempDir Path root) throws Exception {
    Path worktree = Files.createDirectories(root.resolve("ABC-8-proj"));
    var runtime = claudeRuntime().build(new FakeClock());
    runtime.provisioning().provisionWorktree(AgentWorktree.of(worktree, root));
    ClaudeTrust.forget(ClaudeTrust.configFile(FakeHost.machine()), worktree);

    runtime.launch().beforeLaunch(worktree);

    boolean trusted =
        new JsonMapper()
            .readTree(Files.readString(ClaudeTrust.configFile(FakeHost.machine())))
            .path("projects")
            .path(worktree.toRealPath().toString())
            .path("hasTrustDialogAccepted")
            .asBoolean(false);
    assertThat(trusted).isTrue();
  }

  @Test
  void deniesTheQuestionDialogSoAnAnswerRelayedToTheSessionIsNotHeldBehindIt() {
    String json = ClaudeSettingsJson.settingsJson(null, List.of(), List.of());

    List<String> deny = new ArrayList<>();
    new JsonMapper()
        .readTree(json)
        .path("permissions")
        .path("deny")
        .forEach(n -> deny.add(n.asString("")));

    assertThat(deny).containsExactly("AskUserQuestion");
  }
}
