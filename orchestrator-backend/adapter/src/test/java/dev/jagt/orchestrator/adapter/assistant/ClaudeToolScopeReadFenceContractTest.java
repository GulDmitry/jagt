package dev.jagt.orchestrator.adapter.assistant;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.service.gate.ReadGate;
import dev.jagt.orchestrator.service.gate.ReadScopes.ReadScope;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ClaudeToolScopeReadFenceContractTest {

  @TempDir private Path worktree;

  @ParameterizedTest
  @ValueSource(
      strings = {
        "git log --no-ext-diff --no-textconv --oneline -5",
        "git -C . diff --no-ext-diff --no-textconv HEAD",
        "git log --no-ext-diff --no-textconv --grep='fix bug'",
        "git -C . ls-tree -r HEAD",
        "git cat-file -p HEAD",
        "git status",
        "grep -r -n needle src",
        "rg -n needle src",
        "cat README.md",
        "head -n 5 README.md",
        "tail -n 5 README.md",
        "ls -l",
        "wc -l README.md",
        "find . -name '*.md'"
      })
  void runsRowTheTableNamesThroughEachDriversFence(String command) {
    String program = command.substring(0, command.indexOf(' '));
    ReadScope scope = new ReadScope(List.of(worktree), List.of(), true);

    assertThat(ReadGate.refusal(scope, "Bash", Map.of("command", command), worktree.toString()))
        .isEmpty();
    assertThat(
            ClaudeToolScope.of(
                    RoundReadTools.SHELL,
                    RoundReadTools.REFUSED_SHELL,
                    RoundReadTools.REFUSED_READ,
                    false)
                .allow())
        .contains("Bash(" + program + ":*)");
    assertThat(
            OpenCodeScope.of(
                    RoundReadTools.SHELL,
                    RoundReadTools.REFUSED_SHELL,
                    RoundReadTools.REFUSED_READ,
                    false,
                    true,
                    List.of(worktree),
                    List.of())
                .bashAllowed())
        .contains(program + "*");
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "git push origin main",
        "git -C . push",
        "git -C . merge main",
        "git -C . -c diff.external=x diff",
        "git -c core.pager=id log",
        "git log --no-ext-diff --no-textconv > out.txt",
        "git log --no-ext-diff --no-textconv 2>&1",
        "git log --no-ext-diff --no-textconv $(id)",
        "git log --no-ext-diff --no-textconv `id`",
        "git log --no-ext-diff --no-textconv; ls",
        "git log --no-ext-diff --no-textconv && ls",
        "git log --no-ext-diff --no-textconv | sh",
        "git log --no-ext-diff --no-textconv 'open",
        "git log --no-ext-diff --no-textconv --output=out.txt",
        "git log --no-ext-diff --no-textconv --format=%GS",
        "git log",
        "git -C /etc log --no-ext-diff --no-textconv",
        "find . -exec rm {} ;",
        "find . -delete",
        "find . -fprint out",
        "rg --pre sh needle",
        "cat /etc/passwd",
        "cat ../../outside",
        "./gradlew test",
        "make",
        "curl -sS http://example.test",
        "touch b.txt"
      })
  void refusesRowTheTableDoesNotNameThroughTheGate(String command) {
    ReadScope scope = new ReadScope(List.of(worktree), List.of(), true);

    assertThat(ReadGate.refusal(scope, "Bash", Map.of("command", command), worktree.toString()))
        .isPresent();
  }
}
