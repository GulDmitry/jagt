package dev.jagt.orchestrator.guard;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.guard.check.CommandCheck;
import dev.jagt.orchestrator.guard.check.CommandCheck.Verdict;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class BashCallTest {

  @Tag("scenario:guards/a-write-by-the-reviewer-or-by-another-agent")
  @ParameterizedTest(name = "agent {0} runs {1}: refused {2}")
  @CsvSource(
      delimiterString = " ⇒ ",
      textBlock =
          """
          jagt-reviewer ⇒ git commit -m x ⇒ true
          jagt-implementer ⇒ git commit -m x ⇒ false
          jagt-implementer ⇒ ls -la ⇒ false
          jagt-implementer ⇒ rm -rf openspec/changes/abc-42 ⇒ true
          """)
  void readOnlyGuardJudgesTheReviewerAlone(
      String agent, String command, boolean refused, @TempDir Path directory) {
    CommandCheck call =
        new Guards(directory, directory).named("bash-call", List.of()).orElseThrow();

    Verdict verdict = call.judge(agent + "\n" + command);

    assertThat(verdict instanceof Verdict.Refused).isEqualTo(refused);
  }

  @Tag("scenario:guards/a-call-two-guards-refuse")
  @Test
  void everyGuardThatRefusesIsReportedOnItsOwnLine(@TempDir Path directory) {
    CommandCheck call =
        new Guards(directory, directory).named("bash-call", List.of()).orElseThrow();

    Verdict verdict = call.judge("jagt-reviewer\nrm -rf openspec/changes/abc-42");

    assertThat(verdict)
        .isInstanceOfSatisfying(
            Verdict.Refused.class,
            refused ->
                assertThat(refused.reason().lines())
                    .hasSize(2)
                    .anyMatch(line -> line.contains("read-only"))
                    .anyMatch(line -> line.contains("openspec")));
  }

  @Tag("scenario:guards/a-write-by-the-reviewer-or-by-another-agent")
  @Test
  void callWithNoAgentLineJudgesItsCommand(@TempDir Path directory) {
    CommandCheck call =
        new Guards(directory, directory).named("bash-call", List.of()).orElseThrow();

    Verdict verdict = call.judge("\nrm -rf openspec/changes/abc-42");

    assertThat(verdict).isInstanceOf(Verdict.Refused.class);
  }

  @Test
  void callWithNoCommandLinePasses(@TempDir Path directory) {
    CommandCheck call =
        new Guards(directory, directory).named("bash-call", List.of()).orElseThrow();

    Verdict verdict = call.judge("jagt-reviewer");

    assertThat(verdict).isEqualTo(Verdict.pass());
  }
}
