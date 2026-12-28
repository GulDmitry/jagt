package dev.jagt.orchestrator.protocol;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.protocol.CommandLine.Compound;
import dev.jagt.orchestrator.protocol.CommandLine.Opaque;
import dev.jagt.orchestrator.protocol.CommandLine.Simple;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class CommandLineTest {

  @Test
  void readsWordsOfOneSimpleCommand() {
    assertThat(CommandLine.parse("git  log\t-n 1"))
        .isEqualTo(new Simple(List.of("git", "log", "-n", "1")));
  }

  @Test
  void keepsQuotedTextAsOneWordWhateverItHolds() {
    assertThat(CommandLine.parse("git log --grep='a; b | $(c)' \"d e\""))
        .isEqualTo(new Simple(List.of("git", "log", "--grep=a; b | $(c)", "d e")));
  }

  @Test
  void keepsAnEmptyQuotedWord() {
    assertThat(CommandLine.parse("grep '' a")).isEqualTo(new Simple(List.of("grep", "", "a")));
  }

  @ParameterizedTest
  @ValueSource(strings = {"git log; ls", "git log && ls", "git log || ls", "git log | wc"})
  void readsOperatorJoinedCommandsAsCompound(String line) {
    assertThat(CommandLine.parse(line)).isInstanceOf(Compound.class);
  }

  @Test
  void listsEachSimpleCommandOfCompound() {
    assertThat(CommandLine.parse("git log | wc -l"))
        .isEqualTo(
            new Compound(
                List.of(new Simple(List.of("git", "log")), new Simple(List.of("wc", "-l")))));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "git log > out",
        "git log 2>&1",
        "cat < in",
        "git log $(id)",
        "git log `id`",
        "git log $HOME",
        "git log \"$HOME\"",
        "git log \"`id`\"",
        "git log *",
        "git log a?",
        "git log {a,b}",
        "git log ~",
        "git log \\n",
        "git log\nls",
        "git log 'open",
        "git log \"open",
        "git log #c",
        "git log =ls",
        "git log (a)",
        "git log ;",
        "ls &",
        "; git log",
        "git log ;; ls",
        "",
        "   "
      })
  void refusesLineHoldingWhatOnlyShellCouldSay(String line) {
    assertThat(CommandLine.parse(line)).isInstanceOf(Opaque.class);
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "git log 'open|open quote",
        "git log $HOME|unquoted $",
        "git log \"$HOME\"|expansion in double quotes"
      })
  void namesWhyLineIsOpaque(String line, String cause) {
    assertThat(CommandLine.parse(line)).isEqualTo(new Opaque(cause));
  }

  @Test
  void namesNewlineAsWhyLineIsOpaque() {
    assertThat(CommandLine.parse("git log\nls")).isEqualTo(new Opaque("newline"));
  }

  @Test
  void endsWordAtOperatorWithoutSpace() {
    assertThat(CommandLine.parse("git log|wc"))
        .isEqualTo(
            new Compound(List.of(new Simple(List.of("git", "log")), new Simple(List.of("wc")))));
  }
}
