package dev.jagt.orchestrator.service.gate;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.service.gate.ReadScopes.ReadScope;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class ReadLineTest {

  @TempDir private Path worktree;

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "git log $(id)|one plain command, no redirect",
        "git log > /tmp/x|one plain command, no redirect",
        "git log; ls|one command, never several joined",
        "git log && ls|one command, never several joined",
        "git log --no-ext-diff --no-textconv --format=%GS|jagt refuses %G in a read",
        "curl http://example.test|jagt refuses curl in a read: only",
        "git push origin main|jagt refuses git push in a read: only",
        "git push origin main|diff",
        "git push origin main|log",
        "git push origin main|status",
        "git push origin main|ls-files",
        "git -C /etc log|jagt refuses git -C on anything but one of the round's worktrees",
        "git -C .|jagt refuses git -C in a read: only",
        "git diff main..HEAD|jagt refuses git diff in a read without --no-ext-diff --no-textconv",
        "git diff --no-ext-diff main..HEAD|without --no-ext-diff --no-textconv",
        "git diff --no-textconv main..HEAD|without --no-ext-diff --no-textconv",
        "git status --bogus|jagt refuses git --bogus in a read: only",
        "ls -Z|jagt refuses ls -Z in a read: only -1 -R -S -a -d -h -l -r -t",
        "git status -ia|jagt refuses git -ia in a read: only",
        "git status -5|jagt refuses git -5 in a read: only",
        "git status --long=x --porcelain=/etc/passwd|jagt refuses the path --porcelain=/etc/passwd",
        "ls /etc|jagt refuses the path /etc: a read stays inside the round's worktrees",
        "git ls-files -- a:/etc|jagt refuses the path a:/etc",
        "ls ../x|jagt refuses the path ../x: a read stays inside the round's worktrees",
        "git status --untracked-files=a:../b|jagt refuses the path --untracked-files=a:../b",
        "git status --untracked-files=a,../b|jagt refuses the path --untracked-files=a,../b",
        "git status -u/etc/passwd|jagt refuses the path -u/etc/passwd",
        "git status -su/etc/passwd|jagt refuses the path -su/etc/passwd",
        "git ls-files -- /etc|jagt refuses the path /etc",
        "grep --include=a:/etc needle|jagt refuses the path --include=a:/etc"
      })
  void refusesWithTheReasonOfTheRuleThatStoppedIt(String command, String reason) {
    ReadScope scope = new ReadScope(List.of(worktree), List.of(), true);

    assertThat(ReadLine.refusal(scope, command, worktree)).get().asString().contains(reason);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "git log --no-ext-diff --no-textconv --oneline -5",
        "git log --no-ext-diff --no-textconv -- -x",
        "git log --no-ext-diff --no-textconv --grep=ABC-42 --since=yesterday",
        "git log --no-ext-diff --no-textconv --format=",
        "git log --no-ext-diff --no-textconv --oneline",
        "git log --no-ext-diff --no-textconv -in5",
        "git log --no-ext-diff --no-textconv -i -n 5",
        "git diff --no-ext-diff --no-textconv main..HEAD",
        "git diff --no-ext-diff --no-textconv main...HEAD",
        "git show --no-ext-diff --no-textconv HEAD:src/a.txt",
        "git status",
        "git status -sb",
        "git -C . status",
        "ls src",
        "ls -la",
        "grep -rn needle src",
        "cat a.txt"
      })
  void letsThroughReadTheTableNamesInsideTheWorktree(String command) {
    ReadScope scope = new ReadScope(List.of(worktree), List.of(), true);

    assertThat(ReadLine.refusal(scope, command, worktree)).isEmpty();
  }

  @Test
  void refusesGitChangeDirOnDirectoryThatIsNotRoundWorktree() {
    ReadScope inner = new ReadScope(List.of(worktree.resolve("sub")), List.of(), true);

    assertThat(ReadLine.refusal(inner, "git -C . status", worktree))
        .get()
        .asString()
        .contains("jagt refuses git -C on anything but one of the round's worktrees");
  }

  @Test
  void refusesGitWithNoSubcommand() {
    ReadScope scope = new ReadScope(List.of(worktree), List.of(), true);

    assertThat(ReadLine.refusal(scope, "git", worktree))
        .get()
        .asString()
        .contains("jagt refuses git  in a read: only");
  }
}
