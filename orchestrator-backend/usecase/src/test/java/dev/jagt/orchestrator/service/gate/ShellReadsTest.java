package dev.jagt.orchestrator.service.gate;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.assistant.CheckerReader.Workspace;
import dev.jagt.orchestrator.service.gate.ReadScopes.ReadScope;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class ShellReadsTest {

  @TempDir private Path worktree;

  @ParameterizedTest
  @ValueSource(strings = {"npm test", "npm test -- --watch=false", "make check"})
  void runsCommandTheWorkspaceNames(String command) {
    ReadScope scope =
        new ReadScope(List.of(worktree), List.of(), false)
            .withWorkspace(Optional.of(new Workspace(worktree, List.of("npm test", "make check"))));

    assertThat(ShellReads.shellRefusal(scope, command, worktree)).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {"npm", "npm run test", "make", "npm test; rm -rf x", "npm test | sh"})
  void refusesCommandNoWorkspaceRowStartsWith(String command) {
    ReadScope scope =
        new ReadScope(List.of(worktree), List.of(), false)
            .withWorkspace(Optional.of(new Workspace(worktree, List.of("npm test", "make check"))));

    assertThat(ShellReads.shellRefusal(scope, command, worktree))
        .get()
        .asString()
        .contains("jagt refuses Bash in a read: only the tools it was given may run.");
  }

  @Test
  void runsWorkspaceCommandOfScopeThatHasGitToo() {
    ReadScope scope =
        new ReadScope(List.of(worktree), List.of(), true)
            .withWorkspace(Optional.of(new Workspace(worktree, List.of("npm test"))));

    assertThat(ShellReads.shellRefusal(scope, "npm test", worktree)).isEmpty();
  }

  @Test
  void sendsUnlistedCommandOfScopeWithGitToGitLine() {
    ReadScope scope =
        new ReadScope(List.of(worktree), List.of(), true)
            .withWorkspace(Optional.of(new Workspace(worktree, List.of("npm test"))));

    assertThat(ShellReads.shellRefusal(scope, "git push origin main", worktree))
        .get()
        .asString()
        .contains("jagt refuses git push in a read");
  }

  @Test
  void sendsCurlToTheGitLineWhenNoEnvironmentIsFetchable() {
    ReadScope scope = new ReadScope(List.of(worktree), List.of(), true);

    assertThat(ShellReads.shellRefusal(scope, "curl -sS https://env.test", worktree))
        .get()
        .asString()
        .contains("jagt refuses curl in a read: only");
  }

  @Test
  void refusesShellOfScopeWithNeitherGitNorWorkspace() {
    ReadScope scope = new ReadScope(List.of(worktree), List.of(), false);

    assertThat(ShellReads.shellRefusal(scope, "git status", worktree))
        .get()
        .asString()
        .contains("jagt refuses Bash in a read");
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "curl -sS https://env.test",
        "curl -sS -i https://env.test/api",
        "curl -i -sS https://env.test/a",
        "curl -sS https://env.test#top",
        "curl -sS https://other.test/v1/x"
      })
  void fetchesOneListedEnvironmentWithBareGet(String command) {
    ReadScope scope =
        new ReadScope(
            List.of(worktree),
            List.of(),
            true,
            List.of(),
            List.of("https://env.test", "https://other.test/v1/"));

    assertThat(ShellReads.shellRefusal(scope, command, worktree)).isEmpty();
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "curl https://env.test|a read runs curl -sS [-i] <url> and nothing more",
        "curl -i https://env.test|a read runs curl -sS [-i] <url> and nothing more",
        "curl -sS|a read runs curl -sS [-i] <url> and nothing more",
        "curl -sS -X|a read runs curl -sS [-i] <url> and nothing more",
        "curl -sS https://env.test https://env.test/b|a read runs curl -sS [-i] <url>",
        "curl -sS https://env.test; ls|a read runs curl -sS [-i] <url> and nothing more",
        "curl -sS https://env.testing|jagt refuses fetching https://env.testing",
        "curl -sS https://evil.test|jagt refuses fetching https://evil.test",
        "curl -sS https://other.test/v1|jagt refuses fetching https://other.test/v1: a read"
      })
  void refusesCurlThatIsNotOneBareGetOfListedEnvironment(String command, String reason) {
    ReadScope scope =
        new ReadScope(
            List.of(worktree),
            List.of(),
            true,
            List.of(),
            List.of("https://env.test", "https://other.test/v1/"));

    assertThat(ShellReads.shellRefusal(scope, command, worktree)).get().asString().contains(reason);
  }

  @Test
  void leavesOtherProgramOfFetchingScopeToGitLine() {
    ReadScope scope =
        new ReadScope(List.of(worktree), List.of(), true, List.of(), List.of("https://env.test"));

    assertThat(ShellReads.shellRefusal(scope, "curlx -sS https://env.test", worktree))
        .get()
        .asString()
        .contains("jagt refuses curlx in a read");
  }
}
