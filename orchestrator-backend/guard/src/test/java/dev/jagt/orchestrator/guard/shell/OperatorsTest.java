package dev.jagt.orchestrator.guard.shell;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.guard.shell.Statement.Link;
import java.util.List;
import org.junit.jupiter.api.Test;

class OperatorsTest {

  @Test
  void keepsTheOperandsAfterBacktickSubstitutionWithTheirCommand() {
    List<Statement> script = ShellScript.read("echo `id` b");

    assertThat(script)
        .extracting(Statement::words)
        .containsExactly(List.of("echo"), List.of("id"), List.of("echo", "b"));
  }

  @Test
  void endsTheWordBeforeRedirectWrittenWithoutSpace() {
    Statement plain = ShellScript.read("echo x>f").getFirst();
    Statement both = ShellScript.read("echo y&>g").getFirst();

    assertThat(plain.words()).containsExactly("echo", "x");
    assertThat(plain.redirects()).containsExactly("f");
    assertThat(both.words()).containsExactly("echo", "y");
    assertThat(both.redirects()).containsExactly("g");
  }

  @Test
  void readsParenthesesAfterNoDollarAsGroupNotSubstitution() {
    List<Statement> script = ShellScript.read("(cd a; ls)");

    assertThat(script).extracting(Statement::link).doesNotContain(Link.SUBSTITUTION);
  }

  @Test
  void linksTheCommandAfterPipeOfBothStreamsAsPipe() {
    List<Statement> script = ShellScript.read("ls |& wc");

    assertThat(script).hasSize(2);
    assertThat(script.get(1).link()).isEqualTo(Link.PIPE);
  }
}
