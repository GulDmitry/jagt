package dev.jagt.orchestrator.guard.shell;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class StatementBuilderTest {

  @Test
  void startsEachStatementWithNoRedirectOfTheOneBefore() {
    List<Statement> script = ShellScript.read("cat a > f; ls b");

    assertThat(script.get(0).redirects()).containsExactly("f");
    assertThat(script.get(1).redirects()).isEmpty();
  }

  @Test
  void readsEachSubstitutionOnceWhateverFollowsIt() {
    List<Statement> script = ShellScript.read("echo $(id); ls");

    assertThat(script)
        .extracting(Statement::words)
        .containsExactly(List.of("echo"), List.of("id"), List.of("ls"));
  }

  @Test
  void givesEachHeredocItsOwnBody() {
    List<Statement> script = ShellScript.read("cat <<A\nx\nA\ncat <<B\ny\nB\n");

    assertThat(script.get(0).heredoc()).isEqualTo("x\n");
    assertThat(script.get(1).heredoc()).isEqualTo("y\n");
  }
}
