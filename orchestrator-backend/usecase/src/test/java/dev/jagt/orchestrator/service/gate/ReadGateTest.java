package dev.jagt.orchestrator.service.gate;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.assistant.CheckerReader;
import dev.jagt.orchestrator.service.gate.ReadScopes.ReadScope;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class ReadGateTest {

  @TempDir private Path worktree;

  @Nested
  class ToolAllowlist {
    @ParameterizedTest
    @ValueSource(strings = {"mcp__acme__get_issue", "mcp__whole__add_comment", "StructuredOutput"})
    void letsThroughEveryToolTheReadWasGiven(String tool) {
      ReadScope scope =
          new ReadScope(
              List.of(),
              List.of("mcp__acme__get*", "mcp__whole__add_comment", "StructuredOutput"),
              false,
              List.of("mcp__*__*_delete_*"),
              List.of());

      assertThat(ReadGate.refusal(scope, tool, Map.of(), "/tmp")).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
          "mcp__plugin_acme_browser__new_page",
          "mcp__acme__save_note",
          "mcp__whole__save_note",
          "WebFetch",
          "Write"
        })
    void refusesToolTheReadWasNotGivenWhateverTheHumanAllowsElsewhere(String tool) {
      ReadScope scope = new ReadScope(List.of(), List.of("mcp__acme__get*", "mcp__whole"), false);

      assertThat(ReadGate.refusal(scope, tool, Map.of(), "/tmp"))
          .get()
          .asString()
          .contains("refuses " + tool);
    }

    @ParameterizedTest
    @ValueSource(strings = {"mcp__acme__getaxb", "mcp__acme__get", "mcp__acme__get.x"})
    void readsQuestionMarkAndDotInGivenNameAsThemselves(String tool) {
      ReadScope scope = new ReadScope(List.of(), List.of("mcp__acme__get.x?"), false);

      assertThat(ReadGate.refusal(scope, tool, Map.of(), "/tmp"))
          .get()
          .asString()
          .contains("refuses " + tool);
    }

    @Test
    void letsThroughGivenNameCarryingQuestionMarkAndDot() {
      ReadScope scope = new ReadScope(List.of(), List.of("mcp__acme__get.x?"), false);

      assertThat(ReadGate.refusal(scope, "mcp__acme__get.x?", Map.of(), "/tmp")).isEmpty();
    }

    @Test
    void refusesLookThatWouldWriteFile() {
      ReadScope scope =
          new ReadScope(
              List.of(),
              List.of(),
              false,
              List.of(),
              List.of(),
              List.of(),
              List.of("mcp__browser__look"));

      assertThat(
              ReadGate.refusal(
                  scope, "mcp__browser__look", Map.of("filePath", "/tmp/x.png"), "/tmp"))
          .isPresent();
    }

    @Test
    void letsLookWithNoFileArgumentGo() {
      ReadScope scope =
          new ReadScope(
              List.of(),
              List.of(),
              false,
              List.of(),
              List.of(),
              List.of(),
              List.of("mcp__browser__look"));

      assertThat(ReadGate.refusal(scope, "mcp__browser__look", Map.of("format", "png"), "/tmp"))
          .isEmpty();
    }
  }

  @Nested
  class WebFetchAndNavigation {
    @ParameterizedTest
    @ValueSource(
        strings = {
          "http://127.0.0.1:5000",
          "http://127.0.0.1:5000/health",
          "http://127.0.0.1:5000/?a=1",
          "http://127.0.0.1:5000/version"
        })
    void letsWebFetchReachAnEnvironmentTheRoundNamed(String url) {
      ReadScope scope =
          new ReadScope(List.of(), List.of(), true, List.of(), List.of("http://127.0.0.1:5000"));

      assertThat(ReadGate.refusal(scope, "WebFetch", Map.of("url", url), "/tmp")).isEmpty();
    }

    @Test
    void letsWebFetchReachEveryPathBelowAnEnvironmentTheRoundNamedWithTrailingSlash() {
      ReadScope scope =
          new ReadScope(
              List.of(), List.of(), true, List.of(), List.of("http://127.0.0.1:5000/api/"));

      assertThat(
              ReadGate.refusal(
                  scope, "WebFetch", Map.of("url", "http://127.0.0.1:5000/api/v2/quotes"), "/tmp"))
          .isEmpty();
    }

    @Test
    void refusesWebFetchOutsideAnEnvironmentTheRoundNamedWithTrailingSlash() {
      ReadScope scope =
          new ReadScope(
              List.of(), List.of(), true, List.of(), List.of("http://127.0.0.1:5000/api/"));

      assertThat(
              ReadGate.refusal(
                  scope, "WebFetch", Map.of("url", "https://example.org/api/v2"), "/tmp"))
          .isPresent();
    }

    @Test
    void letsNavigationToListedEnvironmentGo() {
      ReadScope scope =
          new ReadScope(
              List.of(),
              List.of(),
              false,
              List.of("mcp__*__navigate*"),
              List.of("https://stage.alpha.test"),
              List.of("mcp__browser__go"),
              List.of());

      assertThat(
              ReadGate.refusal(
                  scope,
                  "mcp__browser__go",
                  Map.of("url", "https://stage.alpha.test/quotes"),
                  "/tmp"))
          .isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://prod.alpha.test/quotes", ""})
    void refusesNavigationToAnyOtherHostOrToNoUrl(String url) {
      ReadScope scope =
          new ReadScope(
              List.of(),
              List.of(),
              false,
              List.of(),
              List.of("https://stage.alpha.test"),
              List.of("mcp__browser__go"),
              List.of());

      assertThat(ReadGate.refusal(scope, "mcp__browser__go", Map.of("url", url), "/tmp"))
          .get()
          .asString()
          .contains("the environments the role names");
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
          "http://127.0.0.1:5001/health",
          "http://127.0.0.1:5000.evil.test/",
          "https://example.org/",
          "http://127.0.0.1:5000@evil.test/"
        })
    void refusesWebFetchOfAnyUrlNoEnvironmentNamesWithItsReason(String url) {
      ReadScope scope =
          new ReadScope(List.of(), List.of(), true, List.of(), List.of("http://127.0.0.1:5000"));

      assertThat(ReadGate.refusal(scope, "WebFetch", Map.of("url", url), "/tmp"))
          .get()
          .asString()
          .contains("refuses fetching " + url)
          .contains("the environments the role names");
    }
  }

  @Nested
  class CurlAndWriteVerbs {
    @ParameterizedTest
    @ValueSource(
        strings = {
          "curl -sS http://127.0.0.1:5000/version",
          "curl -sS -i 'http://127.0.0.1:5000/quotes?id=1'",
          "curl -i -sS http://127.0.0.1:5000/version",
          "curl -sS http://127.0.0.1:5000/version -i"
        })
    void letsCurlGetReachAnEnvironmentTheRoundNamed(String command) {
      ReadScope scope =
          new ReadScope(List.of(), List.of(), true, List.of(), List.of("http://127.0.0.1:5000"));

      assertThat(ReadGate.refusal(scope, "Bash", Map.of("command", command), "/tmp")).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
          "curl -sS http://127.0.0.1:5001/version",
          "curl -sS http://127.0.0.1:5000@evil.test/",
          "curl -sS -X POST http://127.0.0.1:5000/quotes",
          "curl -sS http://127.0.0.1:5000/ -o /tmp/page",
          "curl -sS http://127.0.0.1:5000/$(id)",
          "curl -sS http://127.0.0.1:5000/;id",
          "curl http://127.0.0.1:5000/",
          "curl -sS -K /tmp/config http://127.0.0.1:5000/",
          "curl -sS http://127.0.0.1:5000/a http://127.0.0.1:5000/b"
        })
    void refusesCurlThatIsMoreThanPlainGetOfNamedEnvironment(String command) {
      ReadScope scope =
          new ReadScope(List.of(), List.of(), true, List.of(), List.of("http://127.0.0.1:5000"));

      assertThat(ReadGate.refusal(scope, "Bash", Map.of("command", command), "/tmp"))
          .get()
          .asString()
          .contains("refuses");
    }

    @Test
    void refusesWriteVerbMidNameThatOnlyGlobAllowed() {
      ReadScope scope =
          new ReadScope(
              List.of(),
              List.of("mcp__acme__get*"),
              false,
              List.of("mcp__*__*_delete_*"),
              List.of());

      assertThat(ReadGate.refusal(scope, "mcp__acme__get_and_delete_issue", Map.of(), "/tmp"))
          .get()
          .asString()
          .contains("refuses mcp__acme__get_and_delete_issue");
    }

    @Test
    void letsThroughWriteVerbMidNameTheHumanNamedExactly() {
      ReadScope scope =
          new ReadScope(
              List.of(),
              List.of("mcp__acme__get*", "mcp__acme__get_and_delete_issue"),
              false,
              List.of("mcp__*__*_delete_*"),
              List.of());

      assertThat(ReadGate.refusal(scope, "mcp__acme__get_and_delete_issue", Map.of(), "/tmp"))
          .isEmpty();
    }
  }

  @Nested
  class GitReadCommands {
    @ParameterizedTest
    @ValueSource(
        strings = {
          "git log --no-ext-diff --no-textconv --oneline -5",
          "git diff --no-ext-diff --no-textconv main..HEAD",
          "git show --no-ext-diff --no-textconv HEAD:src/a.txt",
          "git diff --no-ext-diff --no-textconv --output-indicator-new=+ -U3 HEAD",
          "git log --no-ext-diff --no-textconv --grep=ABC-42 --format=%h:%s",
          "git status -uno",
          "git -C . log --no-ext-diff --no-textconv",
          "git status",
          "git blame --no-ext-diff --no-textconv -L10,20 a.txt",
          "git log --no-ext-diff --no-textconv -- docs/café.md",
          "git log --no-ext-diff --no-textconv --grep 'ABC-42 fix'",
          "git log  --no-ext-diff --no-textconv",
          "git -C . ls-tree -r HEAD",
          "git cat-file -p HEAD",
          "grep -r -n needle src",
          "grep -rn needle src",
          "ls -la",
          "git status -sb",
          "git log --no-ext-diff --no-textconv -in5",
          "ls -l"
        })
    void runsReadOnlyGitCommandInsideTheWorktrees(String command) {
      ReadScope scope = new ReadScope(List.of(worktree), List.of(), true);

      assertThat(ReadGate.refusal(scope, "Bash", Map.of("command", command), worktree.toString()))
          .isEmpty();
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
          "awk 'BEGIN{system(\"id\")}'",
          "tmux send-keys -t master 'deploy' Enter",
          "curl -s http://example.test/?d=x",
          "git push origin main",
          "git log; curl http://example.test",
          "git log | sh",
          "git log $(id)",
          "git diff --no-index /dev/null ~/.ssh/id_rsa",
          "git log --output=/tmp/x",
          "git log --ou=/tmp/x",
          "git blame --contents /etc/passwd a.txt",
          "git diff /etc/passwd /dev/null",
          "git -C /etc log",
          "git -C .",
          "git diff ../../other",
          "GIT_DIR=/tmp git log",
          "git -c core.pager=id log",
          "grep -rP needle src",
          "ls -lZ",
          "grep -rn=x src",
          "git log --no-ext-diff --no-textconv -iS/etc/passwd"
        })
    void refusesEveryShellLineButReadOnlyGitCommandInsideTheWorktrees(String command) {
      ReadScope scope = new ReadScope(List.of(worktree), List.of(), true);

      assertThat(ReadGate.refusal(scope, "Bash", Map.of("command", command), worktree.toString()))
          .isPresent();
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
          "git diff --no-ext-diff --no-textconv {/etc/passwd,README}",
          "git diff --no-ext-diff --no-textconv .{.,}/x README",
          "git diff --no-ext-diff --no-textconv {~/.ssh/known_hosts,README}",
          "git diff --no-ext-diff --no-textconv HEAD~1",
          "git diff --no-ext-diff --no-textconv *",
          "git diff --no-ext-diff --no-textconv =ls",
          "git log --no-ext-diff --no-textconv --format=%GS"
        })
    void refusesLineTheShellWouldNotPassOnLiterally(String command) {
      ReadScope scope = new ReadScope(List.of(worktree), List.of(), true);

      assertThat(ReadGate.refusal(scope, "Bash", Map.of("command", command), worktree.toString()))
          .isPresent();
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
          "Edit|src/A.java",
          "Write|src/A.java",
          "NotebookEdit|a.ipynb",
          "Bash|./gradlew build",
          "Bash|npm run build",
          "Bash|git commit -m x",
          "Bash|git push origin main"
        })
    void refusesEditWriteBuildAndPushOfAnyRead(String tool, String target) {
      ReadScope scope = new ReadScope(List.of(worktree), List.of(), true);

      assertThat(
              ReadGate.refusal(
                  scope, tool, Map.of("command", target, "file_path", target), worktree.toString()))
          .isPresent();
    }

    @Test
    void refusesGitInDirectoryInsideWorktreeThatIsNotTheWorktree() throws Exception {
      Files.createDirectories(worktree.resolve("vendor/x"));
      ReadScope scope = new ReadScope(List.of(worktree), List.of(), true);

      assertThat(
              ReadGate.refusal(
                  scope, "Bash", Map.of("command", "git -C vendor/x status"), worktree.toString()))
          .get()
          .asString()
          .contains("git -C");
    }

    @Test
    void refusesGitToReadThatWasGivenNoShell() {
      ReadScope scope = new ReadScope(List.of(worktree), List.of(), false);

      assertThat(ReadGate.refusal(scope, "Bash", Map.of("command", "git log"), worktree.toString()))
          .isPresent();
    }
  }

  @Nested
  class GitPathContainment {
    @ParameterizedTest
    @ValueSource(
        strings = {
          "git blame --no-ext-diff --no-textconv --ignore-revs-file=/etc/passwd a.txt",
          "git diff --no-ext-diff --no-textconv -O/etc/passwd",
          "git ls-files --exclude-from=/etc/passwd",
          "git ls-files -X/etc/passwd",
          "git diff --no-ext-diff --no-textconv --textconv",
          "git diff HEAD",
          "git show --no-ext-diff HEAD"
        })
    void refusesGitOptionOrPathItDoesNotKnowToStayInsideTheWorktrees(String command) {
      ReadScope scope = new ReadScope(List.of(worktree), List.of(), true);

      assertThat(ReadGate.refusal(scope, "Bash", Map.of("command", command), worktree.toString()))
          .isPresent();
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
          "git diff --no-ext-diff --no-textconv /etc/passwd",
          "git diff --no-ext-diff --no-textconv ../../other",
          "git log --no-ext-diff --no-textconv --since=/etc/passwd",
          "git show --no-ext-diff --no-textconv HEAD:../../x"
        })
    void namesTheEscapingPathOfGitCommandThatOtherwiseQualifies(String command) {
      ReadScope scope = new ReadScope(List.of(worktree), List.of(), true);

      assertThat(ReadGate.refusal(scope, "Bash", Map.of("command", command), worktree.toString()))
          .get()
          .asString()
          .contains("jagt refuses the path");
    }

    @Test
    void judgesPathAfterGitChangeDirOptionInsideTheWorktreeItNamed() throws Exception {
      Path repository = Files.createDirectories(worktree.resolve("sub/a"));
      ReadScope scope = new ReadScope(List.of(repository), List.of(), true);

      assertThat(
              ReadGate.refusal(
                  scope,
                  "Bash",
                  Map.of("command", "git -C sub/a diff --no-ext-diff --no-textconv ../a/x"),
                  worktree.toString()))
          .isEmpty();
    }

    @Test
    void readsGitPathThatIsLinkOutOfTheWorktreeAsTheLinkItselfNotWhereItLeads() throws Exception {
      Files.createSymbolicLink(worktree.resolve("shared"), Files.createTempDirectory("outside"));
      ReadScope scope = new ReadScope(List.of(worktree), List.of(), true);

      assertThat(
              ReadGate.refusal(
                  scope,
                  "Bash",
                  Map.of("command", "git diff --no-ext-diff --no-textconv shared"),
                  worktree.toString()))
          .isEmpty();
    }

    @Test
    void namesWhatToWriteInsteadOfRevisionSuffix() {
      ReadScope scope = new ReadScope(List.of(worktree), List.of(), true);

      assertThat(
              ReadGate.refusal(
                  scope,
                  "Bash",
                  Map.of("command", "git show --no-ext-diff --no-textconv HEAD~1"),
                  worktree.toString()))
          .get()
          .asString()
          .contains("a SHA, A..B, A...B, --skip=N -n 1");
    }
  }

  @Nested
  class FileAndSearchAccess {
    @ParameterizedTest
    @ValueSource(strings = {"src/a.txt", "./README.md"})
    void readsFileInsideTheWorktrees(String path) {
      ReadScope scope = new ReadScope(List.of(worktree), List.of(), false);

      assertThat(ReadGate.refusal(scope, "Read", Map.of("file_path", path), worktree.toString()))
          .isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/etc/passwd", "~/.ssh/id_rsa", "../master-token"})
    void refusesFileOutsideTheWorktrees(String path) {
      ReadScope scope = new ReadScope(List.of(worktree), List.of(), false);

      assertThat(ReadGate.refusal(scope, "Read", Map.of("file_path", path), worktree.toString()))
          .get()
          .asString()
          .contains("inside the round's worktrees");
    }

    @Test
    void refusesLinkInsideTheWorktreesThatLeadsOutOfThem() throws Exception {
      Files.createSymbolicLink(worktree.resolve("keys"), Path.of("/etc"));
      ReadScope scope = new ReadScope(List.of(worktree), List.of(), false);

      assertThat(
              ReadGate.refusal(
                  scope, "Read", Map.of("file_path", "keys/passwd"), worktree.toString()))
          .isPresent();
    }

    @Test
    void refusesSearchNamingNoPathFromOutsideTheWorktrees() {
      ReadScope scope = new ReadScope(List.of(worktree), List.of(), false);

      assertThat(ReadGate.refusal(scope, "Grep", Map.of("pattern", "token"), "/etc")).isPresent();
    }

    @Test
    void searchesTheWorktreeItRunsInWhenNoPathIsNamed() {
      ReadScope scope = new ReadScope(List.of(worktree), List.of(), false);

      assertThat(
              ReadGate.refusal(scope, "Grep", Map.of("pattern", "\\.\\./x"), worktree.toString()))
          .isEmpty();
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
          "/etc/*",
          "../**/*",
          "~/.ssh/*",
          "{../,}secret.txt",
          "{..,x}/secret.txt",
          ".{.,}/secret.txt",
          "src/{a,b}.txt"
        })
    void refusesGlobPatternThatCouldReachOutOfTheWorktrees(String pattern) {
      ReadScope scope = new ReadScope(List.of(worktree), List.of(), false);

      assertThat(ReadGate.refusal(scope, "Glob", Map.of("pattern", pattern), worktree.toString()))
          .isPresent();
    }
  }

  @Nested
  class WorkspaceWrites {
    @Test
    void writesAndEditsInsideTheWorkspaceAndNowhereElse(@TempDir Path elsewhere) {
      Path workspace = worktree.resolve("ws");
      ReadScope scope =
          new ReadScope(List.of(worktree), List.of(), false)
              .withWorkspace(Optional.of(new CheckerReader.Workspace(workspace, List.of())));

      assertThat(
              ReadGate.refusal(
                  scope, "Write", Map.of("file_path", workspace + "/flows/a.ts"), "/tmp"))
          .isEmpty();
      assertThat(
              ReadGate.refusal(scope, "Edit", Map.of("file_path", workspace + "/index.md"), "/tmp"))
          .isEmpty();
      assertThat(ReadGate.refusal(scope, "Write", Map.of("file_path", elsewhere + "/a.ts"), "/tmp"))
          .get()
          .asString()
          .contains("only its workspace");
      assertThat(
              ReadGate.refusal(
                  scope, "Write", Map.of("file_path", workspace + "/../role.yml"), "/tmp"))
          .isPresent();
      assertThat(ReadGate.refusal(scope, "NotebookEdit", Map.of(), "/tmp")).isPresent();
    }

    @Test
    void flowAimedPastTheEnvironmentsIsRefused() {
      Path workspace = worktree.resolve("ws");
      ReadScope scope =
          new ReadScope(List.of(worktree), List.of(), false)
              .withWorkspace(
                  Optional.of(
                      new CheckerReader.Workspace(
                          workspace, List.of("BASE_URL=https://dev.example.test npx test"))));
      String listed = "BASE_URL=https://dev.example.test npx test";

      assertThat(ReadGate.refusal(scope, "Bash", Map.of("command", listed + " a.spec.ts"), "/tmp"))
          .isEmpty();
      assertThat(
              ReadGate.refusal(
                  scope,
                  "Bash",
                  Map.of("command", listed.replace("dev.example.test", "evil.example.test")),
                  "/tmp"))
          .isPresent();
      assertThat(ReadGate.refusal(scope, "Bash", Map.of("command", listed + "; rm -rf /"), "/tmp"))
          .isPresent();
      assertThat(
              ReadGate.refusal(
                  scope, "Bash", Map.of("command", "cd " + workspace + " && " + listed), "/tmp"))
          .isPresent();
    }

    @Test
    void writesNothingWhereNoWorkspaceIsHeld() {
      ReadScope scope = new ReadScope(List.of(worktree), List.of(), false);

      assertThat(ReadGate.refusal(scope, "Edit", Map.of("file_path", worktree + "/a"), "/tmp"))
          .isPresent();
    }
  }
}
