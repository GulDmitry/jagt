package dev.jagt.orchestrator.guard.shell;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class QuotesTest {

  @Test
  void readsBacktickSubstitutionInsideQuotesAsStatementAfterItsParent() {
    List<Statement> script = ShellScript.read("echo \"a `id` b\"");

    assertThat(script)
        .extracting(Statement::words)
        .containsExactly(List.of("echo", "a `id` b"), List.of("id"));
  }

  @ParameterizedTest(name = "{0}")
  @ValueSource(strings = {"echo \"a $(id\"", "echo \"a `id\""})
  void readsAnUnclosedSubstitutionInsideQuotesAsPlainText(String text) {
    List<Statement> script = ShellScript.read(text);

    assertThat(script).hasSize(1);
    assertThat(script.getFirst().words()).hasSize(2);
  }

  @Test
  void keepsAnEmptyQuotedWordAndAnEscapedQuote() {
    Statement statement = ShellScript.read("echo \"\" \"a\\\"b\" \"c\\d\" e#f").getFirst();

    assertThat(statement.words()).containsExactly("echo", "", "a\"b", "c\\d", "e#f");
  }
}
