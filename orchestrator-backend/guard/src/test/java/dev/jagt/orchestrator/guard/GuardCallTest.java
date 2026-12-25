package dev.jagt.orchestrator.guard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class GuardCallTest {

  @ParameterizedTest(name = "{0} is given {1}: exit {2}")
  @CsvSource(
      delimiterString = " ⇒ ",
      textBlock =
          """
          no-poll-loop ⇒ until [ -f x ]; do sleep 1; done ⇒ 2
          no-change-dir-delete ⇒ rm -rf openspec/changes/abc-42 ⇒ 2
          reviewer-read-only ⇒ git commit -m x ⇒ 2
          no-poll-loop ⇒ ls ⇒ 0
          reviewer-read-only ⇒ git log ⇒ 0
          """)
  void exitsTwoToBlockAndZeroToPass(String guard, String stdin, int exit, @TempDir Path directory) {
    GuardCall call =
        new GuardCall(
            directory,
            new ByteArrayInputStream(stdin.getBytes(StandardCharsets.UTF_8)),
            new PrintStream(new ByteArrayOutputStream(), true, StandardCharsets.UTF_8));

    int actual = call.run(directory.toString(), guard);

    assertThat(actual).isEqualTo(exit);
  }

  @Test
  void printsTheRefusalReasonAlone(@TempDir Path directory) {
    ByteArrayOutputStream stderr = new ByteArrayOutputStream();
    GuardCall call =
        new GuardCall(
            directory,
            new ByteArrayInputStream("watch df".getBytes(StandardCharsets.UTF_8)),
            new PrintStream(stderr, true, StandardCharsets.UTF_8));

    call.run(directory.toString(), "no-poll-loop");

    assertThat(stderr.toString(StandardCharsets.UTF_8))
        .startsWith("Refused: this waits by polling")
        .endsWith("gh run watch --exit-status." + System.lineSeparator())
        .hasLineCount(1);
  }

  @Test
  void printsNothingWhenTheCallPasses(@TempDir Path directory) {
    ByteArrayOutputStream stderr = new ByteArrayOutputStream();
    GuardCall call =
        new GuardCall(
            directory,
            new ByteArrayInputStream("ls".getBytes(StandardCharsets.UTF_8)),
            new PrintStream(stderr, true, StandardCharsets.UTF_8));

    call.run(directory.toString(), "no-poll-loop");

    assertThat(stderr.toString(StandardCharsets.UTF_8)).isEmpty();
  }

  @Tag("scenario:guards/a-guard-that-cannot-run-names-itself")
  @Test
  void namesTheGuardAndTheCauseWhenNoGuardHasThatName(@TempDir Path directory) {
    ByteArrayOutputStream stderr = new ByteArrayOutputStream();
    GuardCall call =
        new GuardCall(
            directory,
            new ByteArrayInputStream("ls".getBytes(StandardCharsets.UTF_8)),
            new PrintStream(stderr, true, StandardCharsets.UTF_8));

    int exit = call.run(directory.toString(), "no-such-guard");

    assertThat(exit).isEqualTo(1);
    assertThat(stderr.toString(StandardCharsets.UTF_8))
        .isEqualTo("guard failed rule=no-such-guard cause=no such guard" + System.lineSeparator());
  }

  @Test
  void namesNoGuardWhenTheScriptGivesNoArgument(@TempDir Path directory) {
    ByteArrayOutputStream stderr = new ByteArrayOutputStream();
    GuardCall call =
        new GuardCall(
            directory,
            new ByteArrayInputStream("ls".getBytes(StandardCharsets.UTF_8)),
            new PrintStream(stderr, true, StandardCharsets.UTF_8));

    int exit = call.run();

    assertThat(exit).isEqualTo(1);
    assertThat(stderr.toString(StandardCharsets.UTF_8))
        .isEqualTo("guard failed rule=none cause=no guard named" + System.lineSeparator());
  }

  @Test
  void namesNoGuardWhenTheScriptGivesOnlyTheStateDirectory(@TempDir Path directory) {
    ByteArrayOutputStream stderr = new ByteArrayOutputStream();
    GuardCall call =
        new GuardCall(
            directory,
            new ByteArrayInputStream("ls".getBytes(StandardCharsets.UTF_8)),
            new PrintStream(stderr, true, StandardCharsets.UTF_8));

    int exit = call.run(directory.toString());

    assertThat(exit).isEqualTo(1);
    assertThat(stderr.toString(StandardCharsets.UTF_8))
        .isEqualTo("guard failed rule=none cause=no guard named" + System.lineSeparator());
  }

  @Test
  void namesTheGuardAndRethrowsWhenTheCallCannotBeRead(@TempDir Path directory) throws IOException {
    ByteArrayOutputStream stderr = new ByteArrayOutputStream();
    try (InputStream unreadable =
        new FilterInputStream(InputStream.nullInputStream()) {
          @Override
          public int read(byte[] buffer, int offset, int length) throws IOException {
            throw new IOException("Stream closed");
          }
        }) {
      GuardCall call =
          new GuardCall(
              directory, unreadable, new PrintStream(stderr, true, StandardCharsets.UTF_8));

      assertThatThrownBy(() -> call.run(directory.toString(), "no-poll-loop"))
          .isInstanceOf(UncheckedIOException.class);
    }
    assertThat(stderr.toString(StandardCharsets.UTF_8))
        .isEqualTo(
            "guard failed rule=no-poll-loop cause=stdin unreadable: Stream closed"
                + System.lineSeparator());
  }
}
