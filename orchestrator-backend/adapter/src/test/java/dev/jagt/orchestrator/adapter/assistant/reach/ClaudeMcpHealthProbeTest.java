package dev.jagt.orchestrator.adapter.assistant.reach;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import dev.jagt.orchestrator.adapter.ProcessRunner;
import dev.jagt.orchestrator.adapter.agent.ClaudeProperties;
import dev.jagt.orchestrator.config.AssistantProperties;
import dev.jagt.orchestrator.port.agent.McpVerdict;
import dev.jagt.orchestrator.port.agent.RequiredMcpServer;
import dev.jagt.orchestrator.port.agent.RequiredMcpServers;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.port.reach.ReachNeed;
import dev.jagt.orchestrator.testing.FakeHost;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class ClaudeMcpHealthProbeTest {

  @Nested
  class NamedServers {
    @Test
    void namesEveryNamedServerThatIsNotConnected() {
      ProcessRunner runner = mock(ProcessRunner.class);
      when(runner.run(any(Path.class), any(Duration.class), any()))
          .thenReturn(
              new Processes.Result(
                  0,
                  """
                  Checking MCP server health...
                  context7: npx -y @upstash/context7-mcp - ✔ Connected
                  acme gitlab: sh -c exec docker run -i --rm acme/gitlab-mcp - ✘ Failed to connect \
                  — -32000: Connection closed
                  acme tracker: https://mcp.example.com/mcp (HTTP) - ! Needs authentication
                  """,
                  ""));
      RequiredMcpServers required = mock(RequiredMcpServers.class);
      when(required.all())
          .thenReturn(
              List.of(
                  new RequiredMcpServer("codeHost", "web", "acme gitlab"),
                  new RequiredMcpServer("tracker", "", "acme tracker")));

      var verdict =
          new ClaudeMcpHealthProbe(
                  runner,
                  new ClaudeMcpSettings(ClaudeProperties.defaults(), AssistantProperties.empty()),
                  required,
                  mock(Reach.class),
                  FakeHost.machine())
              .verdict();

      assertThat(verdict)
          .isEqualTo(
              new McpVerdict.Down(
                  List.of(
                      "acme gitlab (Failed to connect)", "acme tracker (Needs authentication)")));
    }

    @Test
    void marksNoReachLostForUnusedServersNeedingLogin() {
      ProcessRunner runner = mock(ProcessRunner.class);
      when(runner.run(any(Path.class), any(Duration.class), any()))
          .thenReturn(
              new Processes.Result(
                  0,
                  """
                  acme gitlab: https://mcp.example.com/gitlab - ✔ Connected
                  s1: https://mcp.example.com/1 - ! Needs authentication
                  s2: https://mcp.example.com/2 - ! Needs authentication
                  s3: https://mcp.example.com/3 - ! Needs authentication
                  s4: https://mcp.example.com/4 - ! Needs authentication
                  s5: https://mcp.example.com/5 - ! Needs authentication
                  s6: https://mcp.example.com/6 - ! Needs authentication
                  """,
                  ""));
      RequiredMcpServers required = mock(RequiredMcpServers.class);
      when(required.all())
          .thenReturn(List.of(new RequiredMcpServer("codeHost", "web", "acme gitlab")));
      Reach reach = mock(Reach.class);

      var verdict =
          new ClaudeMcpHealthProbe(
                  runner,
                  new ClaudeMcpSettings(ClaudeProperties.defaults(), AssistantProperties.empty()),
                  required,
                  reach,
                  FakeHost.machine())
              .verdict();

      assertThat(verdict).isEqualTo(new McpVerdict.NoneDown());
      verify(reach, never()).lost(any());
    }

    @Test
    void holdsTheCodeHostsWorkWhenItsServerNeedsLogin() {
      ProcessRunner runner = mock(ProcessRunner.class);
      when(runner.run(any(Path.class), any(Duration.class), any()))
          .thenReturn(
              new Processes.Result(
                  0, "acme gitlab: https://mcp.example.com/gitlab - ! Needs authentication\n", ""));
      RequiredMcpServers required = mock(RequiredMcpServers.class);
      when(required.all())
          .thenReturn(List.of(new RequiredMcpServer("codeHost", "web", "acme gitlab")));
      Reach reach = mock(Reach.class);

      new ClaudeMcpHealthProbe(
              runner,
              new ClaudeMcpSettings(ClaudeProperties.defaults(), AssistantProperties.empty()),
              required,
              reach,
              FakeHost.machine())
          .verdict();

      verify(reach)
          .lost(
              new ReachLost(
                      "claude-mcp",
                      "acme gitlab",
                      List.of("claude"),
                      "MCP server down: acme gitlab (Needs authentication),"
                          + " read through by codeHost web")
                  .withNeed(ReachNeed.NEEDED));
    }

    @Test
    void onlyShowsTheTrackersLossWithoutHoldingWork() {
      ProcessRunner runner = mock(ProcessRunner.class);
      when(runner.run(any(Path.class), any(Duration.class), any()))
          .thenReturn(
              new Processes.Result(
                  0, "acme tracker: https://mcp.example.com/mcp - ! Needs authentication\n", ""));
      RequiredMcpServers required = mock(RequiredMcpServers.class);
      when(required.all())
          .thenReturn(List.of(new RequiredMcpServer("tracker", "", "acme tracker")));
      Reach reach = mock(Reach.class);

      new ClaudeMcpHealthProbe(
              runner,
              new ClaudeMcpSettings(ClaudeProperties.defaults(), AssistantProperties.empty()),
              required,
              reach,
              FakeHost.machine())
          .verdict();

      verify(reach)
          .lost(
              new ReachLost(
                      "claude-mcp",
                      "acme tracker",
                      List.of("claude"),
                      "MCP server down: acme tracker (Needs authentication),"
                          + " read through by tracker")
                  .withNeed(ReachNeed.OPTIONAL));
    }

    @Test
    void clearsTheMarkOfServerThatIsConnected() {
      ProcessRunner runner = mock(ProcessRunner.class);
      when(runner.run(any(Path.class), any(Duration.class), any()))
          .thenReturn(
              new Processes.Result(
                  0, "acme gitlab: https://mcp.example.com/gitlab - ✔ Connected\n", ""));
      RequiredMcpServers required = mock(RequiredMcpServers.class);
      when(required.all())
          .thenReturn(List.of(new RequiredMcpServer("codeHost", "web", "acme gitlab")));
      Reach reach = mock(Reach.class);

      new ClaudeMcpHealthProbe(
              runner,
              new ClaudeMcpSettings(ClaudeProperties.defaults(), AssistantProperties.empty()),
              required,
              reach,
              FakeHost.machine())
          .verdict();

      verify(reach).reached("claude-mcp", "acme gitlab");
    }

    @Test
    void clearsTheMarkOfServerNoSeamNamesAnyMore() {
      ProcessRunner runner = mock(ProcessRunner.class);
      when(runner.run(any(Path.class), any(Duration.class), any()))
          .thenReturn(
              new Processes.Result(
                  0, "acme gitlab: https://mcp.example.com/gitlab - ✔ Connected\n", ""));
      RequiredMcpServers required = mock(RequiredMcpServers.class);
      when(required.all())
          .thenReturn(List.of(new RequiredMcpServer("codeHost", "web", "acme gitlab")));
      Reach reach = mock(Reach.class);
      when(reach.standing())
          .thenReturn(
              List.of(new ReachLost("claude-mcp", "mcp", List.of("claude"), "MCP server down")));

      new ClaudeMcpHealthProbe(
              runner,
              new ClaudeMcpSettings(ClaudeProperties.defaults(), AssistantProperties.empty()),
              required,
              reach,
              FakeHost.machine())
          .verdict();

      verify(reach).reached("", "claude-mcp", "mcp");
    }

    @Test
    void reportsNamedServerTheCliDoesNotListAsDown() {
      ProcessRunner runner = mock(ProcessRunner.class);
      when(runner.run(any(Path.class), any(Duration.class), any()))
          .thenReturn(
              new Processes.Result(
                  0, "context7: npx -y @upstash/context7-mcp - ✔ Connected\n", ""));
      RequiredMcpServers required = mock(RequiredMcpServers.class);
      when(required.all())
          .thenReturn(List.of(new RequiredMcpServer("codeHost", "web", "acme gitlab")));

      var verdict =
          new ClaudeMcpHealthProbe(
                  runner,
                  new ClaudeMcpSettings(ClaudeProperties.defaults(), AssistantProperties.empty()),
                  required,
                  mock(Reach.class),
                  FakeHost.machine())
              .verdict();

      assertThat(verdict).isEqualTo(new McpVerdict.Down(List.of("acme gitlab (not listed)")));
    }

    @Test
    void reportsNamedServerOfDisabledPluginAsDisabled() {
      ProcessRunner runner = mock(ProcessRunner.class);
      when(runner.run(any(Path.class), any(Duration.class), any()))
          .thenReturn(
              new Processes.Result(
                  0,
                  "plugin:acme-tracker:tracker: https://mcp.example.com/mcp - ✔ Connected\n",
                  ""));
      RequiredMcpServers required = mock(RequiredMcpServers.class);
      when(required.all())
          .thenReturn(List.of(new RequiredMcpServer("tracker", "", "plugin:acme-tracker:tracker")));

      var verdict =
          new ClaudeMcpHealthProbe(
                  runner,
                  new ClaudeMcpSettings(
                      new ClaudeProperties("", "", "", List.of("acme-tracker@market")),
                      AssistantProperties.empty()),
                  required,
                  mock(Reach.class),
                  FakeHost.machine())
              .verdict();

      assertThat(verdict)
          .isEqualTo(new McpVerdict.Down(List.of("plugin:acme-tracker:tracker (disabled)")));
    }

    @Test
    void readsTheNamesAgainstTheListOfTheCliInUse() {
      ProcessRunner runner = mock(ProcessRunner.class);
      when(runner.run(any(Path.class), any(Duration.class), any()))
          .thenReturn(
              new Processes.Result(
                  0, "acme gitlab: https://mcp.example.com/gitlab - ✔ Connected\n", ""));
      RequiredMcpServers required = mock(RequiredMcpServers.class);
      when(required.all())
          .thenReturn(List.of(new RequiredMcpServer("codeHost", "web", "acme gitlab")));

      new ClaudeMcpHealthProbe(
              runner,
              new ClaudeMcpSettings(
                  new ClaudeProperties("other-cli", "", "", List.of()),
                  AssistantProperties.empty()),
              required,
              mock(Reach.class),
              FakeHost.machine())
          .verdict();

      verify(runner)
          .run(any(Path.class), any(Duration.class), eq(List.of("other-cli", "mcp", "list")));
    }
  }

  @Nested
  class NothingNamed {
    @Test
    void judgesNoServerAndAsksTheCliNothing() {
      ProcessRunner runner = mock(ProcessRunner.class);
      RequiredMcpServers required = mock(RequiredMcpServers.class);
      when(required.all()).thenReturn(List.of());

      var verdict =
          new ClaudeMcpHealthProbe(
                  runner,
                  new ClaudeMcpSettings(ClaudeProperties.defaults(), AssistantProperties.empty()),
                  required,
                  mock(Reach.class),
                  FakeHost.machine())
              .verdict();

      assertThat(verdict).isEqualTo(new McpVerdict.NoneNamed());
      verifyNoInteractions(runner);
    }

    @Test
    void ignoresServersTheAllowedToolsName() {
      ProcessRunner runner = mock(ProcessRunner.class);
      RequiredMcpServers required = mock(RequiredMcpServers.class);
      when(required.all()).thenReturn(List.of());

      var verdict =
          new ClaudeMcpHealthProbe(
                  runner,
                  new ClaudeMcpSettings(
                      ClaudeProperties.defaults(),
                      AssistantProperties.empty()
                          .withAllowedTools(List.of("mcp__claude_ai_gitlab"))),
                  required,
                  mock(Reach.class),
                  FakeHost.machine())
              .verdict();

      assertThat(verdict).isEqualTo(new McpVerdict.NoneNamed());
      verifyNoInteractions(runner);
    }

    @Test
    void clearsEveryStandingMarkOfTheProbe() {
      RequiredMcpServers required = mock(RequiredMcpServers.class);
      when(required.all()).thenReturn(List.of());
      Reach reach = mock(Reach.class);
      when(reach.standing())
          .thenReturn(
              List.of(
                  new ReachLost("claude-mcp", "acme gitlab", List.of("claude"), "down"),
                  new ReachLost("gh", "git.example.invalid", List.of(), "signed out")));

      new ClaudeMcpHealthProbe(
              mock(ProcessRunner.class),
              new ClaudeMcpSettings(ClaudeProperties.defaults(), AssistantProperties.empty()),
              required,
              reach,
              FakeHost.machine())
          .verdict();

      verify(reach).reached("", "claude-mcp", "acme gitlab");
      verify(reach, never()).reached("", "gh", "git.example.invalid");
    }
  }

  @Nested
  class UnknownAnswers {
    @Test
    void reportsProbeThatFailedAsUnknownRatherThanAsNothingBeingDown() {
      ProcessRunner runner = mock(ProcessRunner.class);
      when(runner.run(any(Path.class), any(Duration.class), any()))
          .thenReturn(new Processes.Result(1, "", "claude: command not found"));
      RequiredMcpServers required = mock(RequiredMcpServers.class);
      when(required.all())
          .thenReturn(List.of(new RequiredMcpServer("codeHost", "web", "acme gitlab")));

      var verdict =
          new ClaudeMcpHealthProbe(
                  runner,
                  new ClaudeMcpSettings(ClaudeProperties.defaults(), AssistantProperties.empty()),
                  required,
                  mock(Reach.class),
                  FakeHost.machine())
              .verdict();

      assertThat(verdict).isEqualTo(new McpVerdict.Unknown());
    }

    @Test
    void logsNoErrorForProbeStoppedWithJagt() {
      ProcessRunner runner = mock(ProcessRunner.class);
      when(runner.run(any(Path.class), any(Duration.class), any()))
          .thenThrow(new Processes.Stopped(List.of("claude", "mcp", "list")));
      RequiredMcpServers required = mock(RequiredMcpServers.class);
      when(required.all())
          .thenReturn(List.of(new RequiredMcpServer("codeHost", "web", "acme gitlab")));

      try (FakeLogCapture log = new FakeLogCapture(ClaudeMcpHealthProbe.class)) {
        new ClaudeMcpHealthProbe(
                runner,
                new ClaudeMcpSettings(ClaudeProperties.defaults(), AssistantProperties.empty()),
                required,
                mock(Reach.class),
                FakeHost.machine())
            .verdict();

        assertThat(log.events()).extracting(ILoggingEvent::getLevel).doesNotContain(Level.ERROR);
      }
    }

    @Test
    void reportsOutputNamingNoServerAsUnknownRatherThanAsNothingBeingDown() {
      ProcessRunner runner = mock(ProcessRunner.class);
      when(runner.run(any(Path.class), any(Duration.class), any()))
          .thenReturn(
              new Processes.Result(
                  0, "No MCP servers configured. Use `claude mcp add` to add one.", ""));
      RequiredMcpServers required = mock(RequiredMcpServers.class);
      when(required.all())
          .thenReturn(List.of(new RequiredMcpServer("codeHost", "web", "acme gitlab")));

      var verdict =
          new ClaudeMcpHealthProbe(
                  runner,
                  new ClaudeMcpSettings(ClaudeProperties.defaults(), AssistantProperties.empty()),
                  required,
                  mock(Reach.class),
                  FakeHost.machine())
              .verdict();

      assertThat(verdict).isEqualTo(new McpVerdict.Unknown());
    }

    @Test
    void refusesToJudgeServersThatAreDeclaredRatherThanResolvedByTheCli() {
      ProcessRunner runner = mock(ProcessRunner.class);
      RequiredMcpServers required = mock(RequiredMcpServers.class);
      when(required.all())
          .thenReturn(List.of(new RequiredMcpServer("codeHost", "web", "acme gitlab")));

      var verdict =
          new ClaudeMcpHealthProbe(
                  runner,
                  new ClaudeMcpSettings(
                      ClaudeProperties.defaults(),
                      AssistantProperties.empty()
                          .withMcpConfig("{\"mcpServers\":{\"acme\":{\"command\":\"x\"}}}")),
                  required,
                  mock(Reach.class),
                  FakeHost.machine())
              .verdict();

      assertThat(verdict).isEqualTo(new McpVerdict.Unknown());
      verifyNoInteractions(runner);
    }

    @Test
    void namesTheLoginDeclaredServerNeedsWhereItCannotJudgeOne() {
      RequiredMcpServers required = mock(RequiredMcpServers.class);
      when(required.all())
          .thenReturn(List.of(new RequiredMcpServer("codeHost", "web", "acme gitlab")));

      try (FakeLogCapture log = new FakeLogCapture(ClaudeMcpHealthProbe.class)) {
        new ClaudeMcpHealthProbe(
                mock(ProcessRunner.class),
                new ClaudeMcpSettings(
                    ClaudeProperties.defaults(),
                    AssistantProperties.empty().withMcpConfig("/opt/acme/servers.json")),
                required,
                mock(Reach.class),
                FakeHost.machine())
            .verdict();

        assertThat(log.events())
            .filteredOn(event -> "mcp probe skipped".equals(event.getMessage()))
            .flatExtracting(ILoggingEvent::getKeyValuePairs)
            .extracting(pair -> pair.key + "=" + pair.value)
            .contains(
                "fix=claude --strict-mcp-config --mcp-config /opt/acme/servers.json"
                    + " --setting-sources user,project,local, then /mcp: a declared server carries"
                    + " its own login");
      }
    }
  }

  @Nested
  class ServerListing {
    @Test
    void readsTheVerdictOfServerWhoseFailureDetailItselfHoldsDash() {
      ProcessRunner runner = mock(ProcessRunner.class);
      when(runner.run(any(Path.class), any(Duration.class), any()))
          .thenReturn(
              new Processes.Result(
                  0,
                  """
                  acme tracker: https://mcp.example.com/mcp (HTTP) - ✘ Failed to connect — HTTP 401 - unauthorized
                  """,
                  ""));
      RequiredMcpServers required = mock(RequiredMcpServers.class);
      when(required.all())
          .thenReturn(List.of(new RequiredMcpServer("tracker", "", "acme tracker")));

      var verdict =
          new ClaudeMcpHealthProbe(
                  runner,
                  new ClaudeMcpSettings(ClaudeProperties.defaults(), AssistantProperties.empty()),
                  required,
                  mock(Reach.class),
                  FakeHost.machine())
              .verdict();

      assertThat(verdict)
          .isEqualTo(new McpVerdict.Down(List.of("acme tracker (Failed to connect)")));
    }

    @Test
    void asksTheCliOnlyOnceWhileItsAnswerIsFresh() {
      ProcessRunner runner = mock(ProcessRunner.class);
      when(runner.run(any(Path.class), any(Duration.class), any()))
          .thenReturn(
              new Processes.Result(
                  0, "acme gitlab: https://mcp.example.com/gitlab - ✔ Connected\n", ""));
      RequiredMcpServers required = mock(RequiredMcpServers.class);
      when(required.all())
          .thenReturn(List.of(new RequiredMcpServer("codeHost", "web", "acme gitlab")));
      var probe =
          new ClaudeMcpHealthProbe(
              runner,
              new ClaudeMcpSettings(ClaudeProperties.defaults(), AssistantProperties.empty()),
              required,
              mock(Reach.class),
              FakeHost.machine());

      probe.verdict();
      var servers = probe.servers();

      assertThat(servers).contains(List.of("acme gitlab"));
      verify(runner, times(1)).run(any(Path.class), any(Duration.class), any());
    }

    @Test
    void asksTheCliAgainWhenTheNamedSetChanged() {
      ProcessRunner runner = mock(ProcessRunner.class);
      when(runner.run(any(Path.class), any(Duration.class), any()))
          .thenReturn(
              new Processes.Result(
                  0,
                  """
                  acme gitlab: https://mcp.example.com/gitlab - ✔ Connected
                  acme tracker: https://mcp.example.com/mcp - ✔ Connected
                  """,
                  ""));
      RequiredMcpServers required = mock(RequiredMcpServers.class);
      when(required.all())
          .thenReturn(List.of(new RequiredMcpServer("codeHost", "web", "acme gitlab")))
          .thenReturn(List.of(new RequiredMcpServer("tracker", "", "acme tracker")));
      var probe =
          new ClaudeMcpHealthProbe(
              runner,
              new ClaudeMcpSettings(ClaudeProperties.defaults(), AssistantProperties.empty()),
              required,
              mock(Reach.class),
              FakeHost.machine());

      probe.verdict();
      probe.verdict();

      verify(runner, times(2)).run(any(Path.class), any(Duration.class), any());
    }

    @Test
    void listsEveryServerTheCliKnowsByNameConnectedOrNot() {
      ProcessRunner runner = mock(ProcessRunner.class);
      when(runner.run(any(Path.class), any(Duration.class), any()))
          .thenReturn(
              new Processes.Result(
                  0,
                  """
                  context7: npx -y @upstash/context7-mcp - ✔ Connected
                  acme tracker: https://mcp.example.com/mcp (HTTP) - ! Needs authentication
                  """,
                  ""));

      var servers =
          new ClaudeMcpHealthProbe(
                  runner,
                  new ClaudeMcpSettings(ClaudeProperties.defaults(), AssistantProperties.empty()),
                  mock(RequiredMcpServers.class),
                  mock(Reach.class),
                  FakeHost.machine())
              .servers();

      assertThat(servers).contains(List.of("context7", "acme tracker"));
    }

    @Test
    void leavesServersOfDisabledPluginOutOfTheList() {
      ProcessRunner runner = mock(ProcessRunner.class);
      when(runner.run(any(Path.class), any(Duration.class), any()))
          .thenReturn(
              new Processes.Result(
                  0,
                  """
                  plugin:acme-tracker:tracker: https://mcp.example.com/mcp (HTTP) - ! Needs authentication
                  context7: npx -y @upstash/context7-mcp - ✔ Connected
                  """,
                  ""));

      var servers =
          new ClaudeMcpHealthProbe(
                  runner,
                  new ClaudeMcpSettings(
                      new ClaudeProperties("", "", "", List.of("acme-tracker@market")),
                      AssistantProperties.empty()),
                  mock(RequiredMcpServers.class),
                  mock(Reach.class),
                  FakeHost.machine())
              .servers();

      assertThat(servers).contains(List.of("context7"));
    }
  }
}
