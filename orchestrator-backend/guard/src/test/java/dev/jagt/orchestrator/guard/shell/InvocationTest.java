package dev.jagt.orchestrator.guard.shell;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class InvocationTest {

  @Test
  void stripsTheWordsThatOnlyWrapTheCommand() {
    Invocation invocation =
        Invocation.of(
            ShellScript.read(
                    "A=1 timeout -k 5 60 env -u B C=2 nice -n 5 ~/bin/gradle-slot ./gradlew --stop")
                .getFirst());

    assertThat(invocation.program()).isEqualTo("gradlew");
    assertThat(invocation.args()).containsExactly("--stop");
  }

  @ParameterizedTest(name = "{0}")
  @ValueSource(strings = {"nice -n", "nice -x", "env -u", "env A=1", "timeout -k"})
  void readsWrapperWithNoCommandAfterItAsItself(String text) {
    Invocation invocation = Invocation.of(ShellScript.read(text).getFirst());

    assertThat(invocation.args()).isEmpty();
  }

  @Test
  void listsOnlyTheOperandsThatAreNoOptions() {
    Invocation invocation = Invocation.of(ShellScript.read("rm -rf a b").getFirst());

    assertThat(invocation.operands()).containsExactly("a", "b");
  }

  @Test
  void hasNoNestedTextWhenShellRunsScriptFile() {
    Invocation invocation = Invocation.of(ShellScript.read("bash script.sh").getFirst());

    assertThat(invocation.nestedText()).isEmpty();
  }

  @Test
  void hasNoNestedTextWhenShellRunsScriptFileWithArguments() {
    Invocation invocation =
        Invocation.of(new ScriptReader("bash script.sh 'rm x'").read().getFirst());

    assertThat(invocation.nestedText()).isEmpty();
  }

  @Test
  void takesTheFirstTextThatIsNoOptionAfterTheCommandOption() {
    Invocation invocation =
        Invocation.of(new ScriptReader("bash -c --norc 'rm x'").read().getFirst());

    assertThat(invocation.nestedText()).contains("rm x");
  }
}
