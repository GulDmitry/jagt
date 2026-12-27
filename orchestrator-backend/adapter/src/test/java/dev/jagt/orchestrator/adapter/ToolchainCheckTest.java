package dev.jagt.orchestrator.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.adapter.agent.ClaudeProperties;
import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.startup.GitIdentity;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ToolchainCheckTest {

  private final HostMachine host = mock(HostMachine.class);
  private final GitIdentity identity = mock(GitIdentity.class);

  @ParameterizedTest
  @CsvSource({"git", "curl", "claude"})
  void refusesToStartNamingTheMissingTool(String tool) {
    when(host.onPath("git")).thenReturn(!"git".equals(tool));
    when(host.onPath("curl")).thenReturn(!"curl".equals(tool));
    when(host.onPath("claude")).thenReturn(!"claude".equals(tool));

    List<Problem> problems =
        new ToolchainCheck(host, ClaudeProperties.defaults(), identity).problems();

    assertThat(problems)
        .singleElement()
        .satisfies(problem -> assertThat(problem.text()).contains(tool));
  }

  @Test
  void namesTheClaudeKeyAndItsFixWhenClaudeCodeIsNotOnPath() {
    when(host.onPath("git")).thenReturn(true);
    when(host.onPath("curl")).thenReturn(true);

    List<Problem> problems =
        new ToolchainCheck(host, ClaudeProperties.defaults(), identity).problems();

    assertThat(problems)
        .singleElement()
        .satisfies(problem -> {
          assertThat(problem.key()).isEqualTo("orchestrator.claude.command");
          assertThat(problem.text()).contains("Install Claude Code");
        });
  }

  @Test
  void reportsNothingWhenEveryToolIsOnPath() {
    when(host.onPath("git")).thenReturn(true);
    when(host.onPath("curl")).thenReturn(true);
    when(host.onPath("claude")).thenReturn(true);

    List<Problem> problems =
        new ToolchainCheck(host, ClaudeProperties.defaults(), identity).problems();

    assertThat(problems).isEmpty();
  }

  @Test
  void looksUpOnlyTheProgramWhenTheClaudeCommandCarriesArguments() {
    when(host.onPath("git")).thenReturn(true);
    when(host.onPath("curl")).thenReturn(true);
    when(host.onPath("claude")).thenReturn(true);
    ClaudeProperties withArguments = new ClaudeProperties("claude --verbose", "", "", List.of());

    List<Problem> problems = new ToolchainCheck(host, withArguments, identity).problems();

    assertThat(problems).isEmpty();
  }

  @Test
  void leavesTheShellToResolveWhenTheClaudeCommandIsAnAbsolutePath() {
    when(host.onPath("git")).thenReturn(true);
    when(host.onPath("curl")).thenReturn(true);
    ClaudeProperties absolute = new ClaudeProperties("/opt/claude/bin/claude", "", "", List.of());

    List<Problem> problems = new ToolchainCheck(host, absolute, identity).problems();

    assertThat(problems).isEmpty();
  }

  @Test
  void notesNothingAboutLeftoverProcessesWhereTheirToolIsOnPath() {
    when(host.onPath("lsof")).thenReturn(true);

    List<Problem> notes = new ToolchainCheck(host, ClaudeProperties.defaults(), identity).notes();

    assertThat(notes).isEmpty();
  }

  @Test
  void notesTheMissingToolWhenLeftoverProcessesCannotBeFound() {
    when(host.onPath("lsof")).thenReturn(false);

    List<Problem> notes = new ToolchainCheck(host, ClaudeProperties.defaults(), identity).notes();

    assertThat(notes).extracting(Problem::key).containsExactly("lsof");
  }

  @Test
  void notesWhatTheHostsGitIdentityLacksBesideTheMissingTool() {
    when(host.onPath("lsof")).thenReturn(false);
    when(identity.notes()).thenReturn(List.of(new Problem("git user.email", "not set")));

    List<Problem> notes = new ToolchainCheck(host, ClaudeProperties.defaults(), identity).notes();

    assertThat(notes).extracting(Problem::key).containsExactly("git user.email", "lsof");
  }
}
