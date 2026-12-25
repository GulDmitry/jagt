package dev.jagt.orchestrator.guard.shell;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.guard.shell.Statement.Link;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ShellScriptTest {

  @Test
  void readsEachCommandOfEachLineAndNewline() {
    List<Statement> script = ShellScript.read("cd x && ls -l | wc\n# note\ncat a; echo b # tail");

    assertThat(script)
        .extracting(Statement::words)
        .containsExactly(
            List.of("cd", "x"),
            List.of("ls", "-l"),
            List.of("wc"),
            List.of("cat", "a"),
            List.of("echo", "b"));
    assertThat(script.get(2).link()).isEqualTo(Link.PIPE);
  }

  @Tag("scenario:guards/a-redirect-inside-quotes-is-data")
  @Test
  void keepsQuotedTextAsOneWordNeverCommand() {
    List<Statement> script = ShellScript.read("echo 'a; rm x' \"b | c\" d\\ e");

    assertThat(script).hasSize(1);
    assertThat(script.getFirst().words()).containsExactly("echo", "a; rm x", "b | c", "d e");
  }

  @Test
  void readsRedirectTargetsAndLeavesFileDescriptorDuplicatesOut() {
    Statement statement =
        ShellScript.read("make 2>&1 >out.txt >> log.txt &>all.txt <in.txt").getFirst();

    assertThat(statement.words()).containsExactly("make");
    assertThat(statement.redirects()).containsExactly("out.txt", "log.txt", "all.txt");
  }

  @Tag("scenario:guards/a-heredoc-body-is-data")
  @Test
  void takesHeredocBodyAsDataOfItsCommandNotAsCommands() {
    List<Statement> script = ShellScript.read("cat <<-'EOF' > a.md\nrm -rf x\nEOF\nls");

    assertThat(script).hasSize(2);
    assertThat(script.getFirst().heredoc()).isEqualTo("rm -rf x\n");
    assertThat(script.getFirst().redirects()).containsExactly("a.md");
  }

  @Test
  void readsSubstitutionAsStatementLinkedToItsParent() {
    List<Statement> script = ShellScript.read("docker kill $(docker ps -q) `date`");

    assertThat(script)
        .extracting(Statement::words)
        .containsExactly(List.of("docker", "kill"), List.of("docker", "ps", "-q"), List.of("date"));
    assertThat(script.get(1).link()).isEqualTo(Link.SUBSTITUTION);
  }

  @Test
  void readsSubstitutionInsideQuotesAsStatementAfterItsParent() {
    List<Statement> script = ShellScript.read("echo \"a $(id) b\"");

    assertThat(script)
        .extracting(Statement::words)
        .containsExactly(List.of("echo", "a $(id) b"), List.of("id"));
  }

  @Tag("scenario:guards/a-substitution-in-front-of-an-operand-hides-nothing")
  @Test
  void keepsOperandsAfterSubstitutionWithTheirCommand() {
    List<Statement> script = ShellScript.read("rm -rf $(pwd) openspec/changes/abc-42");

    assertThat(script)
        .extracting(Statement::words)
        .containsExactly(
            List.of("rm", "-rf"), List.of("pwd"), List.of("rm", "-rf", "openspec/changes/abc-42"));
  }

  @Tag("scenario:guards/a-stop-behind-a-wrapper")
  @Test
  void readsTextThatShellOrEvalRunsInPlace() {
    List<Statement> script = ShellScript.read("sudo bash -lc 'cd a && rm b'; eval ls -l");

    assertThat(script)
        .extracting(Statement::words)
        .containsExactly(List.of("cd", "a"), List.of("rm", "b"), List.of("ls", "-l"));
  }

  @Test
  void keepsTheTextOfAnEmptyShellCommandAsItsOwnStatement() {
    List<Statement> script = ShellScript.read("sh -c ''");

    assertThat(script).hasSize(1);
    assertThat(script.getFirst().words()).startsWith("sh", "-c");
  }

  @Test
  void readsNoMoreThanFiveLevelsOfTextRunInPlace() {
    List<Statement> script = ShellScript.read("eval eval eval eval eval eval rm x");

    assertThat(script).extracting(Statement::words).containsExactly(List.of("eval", "rm", "x"));
  }
}
