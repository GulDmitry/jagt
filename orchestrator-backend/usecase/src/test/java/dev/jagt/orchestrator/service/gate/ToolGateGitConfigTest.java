package dev.jagt.orchestrator.service.gate;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.repo.Remote;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ToolGateGitConfigTest {

  private final ToolGate gate = new ToolGate(List.of());

  @ParameterizedTest
  @Tag("scenario:git-trust/a-session-writes-git-config")
  @ValueSource(
      strings = {
        "git config user.name x",
        "git config --global user.email a@b.c",
        "git config --local user.name x",
        "git config --unset core.fsmonitor",
        "git config --add remote.origin.fetch x",
        "git config set user.name x",
        "git config unset user.name",
        "git -C /wt/ABC-42 config user.email a@b.c",
        "cd /wt && git config user.name x",
        "git config -f .git/config user.name x",
        "git 'config' user.name x"
      })
  void refusesGitConfigWriteOutsideTheWorktreeScope(String line) {
    assertThat(gate.refusal(line, "ABC-42", 8290, Remote.ORIGIN))
        .hasValueSatisfying(reason -> assertThat(reason).contains("git config write"));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "git config user.name",
        "git config --get user.email",
        "git config --get-regexp remote",
        "git config --list",
        "git config --global --list",
        "git config get user.email",
        "git config --type bool core.bare",
        "git config --worktree user.name x",
        "git -c user.name=x commit -m y"
      })
  void allowsReadingGitConfigAndWritingItForTheWorktreeAlone(String line) {
    assertThat(gate.refusal(line, "ABC-42", 8290, Remote.ORIGIN)).isEmpty();
  }
}
