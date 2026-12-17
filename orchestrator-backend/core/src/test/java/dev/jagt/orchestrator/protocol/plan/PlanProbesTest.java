package dev.jagt.orchestrator.protocol.plan;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.plan.Probe;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class PlanProbesTest {

  @Nested
  class ProbeLineReading {
    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
          "command ./gradlew test --tests FooTest | COMMAND | ./gradlew,test,--tests,FooTest | 0",
          "command exit=1 ./scripts/finds-nothing  | COMMAND | ./scripts/finds-nothing           "
              + "| 1",
          "command sh -c 'git status'               | COMMAND | sh,-c,git status                  |"
              + " 0",
          "ref refs/tags/v1                         | REF     | refs/tags/v1                      |"
              + " 0",
          "artifact docs/guide.md                   | ARTIFACT| docs/guide.md                     |"
              + " 0"
        })
    void readsEachProbeKindFromItsLine(String line, Probe.Kind kind, String words, int exit) {
      PlanProbes.Read read = PlanProbes.of("# Plan\n\n```probes\n" + line + "\n```\n");

      assertThat(read.violations()).isEmpty();
      assertThat(read.probes())
          .containsExactly(Probe.specified(kind, List.of(words.split(",")), exit));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
          "command [exit=0] ./gradlew test|command exit=0 ./gradlew test",
          "command [repo=x] ./gradlew test|command repo=x ./gradlew test",
          "command repo=x [exit=1] ./check|command repo=x exit=1 ./check"
        })
    void refusesCommandWhoseOptionIsBracketedNamingTheLineWithoutBrackets(
        String line, String unbracketed) {
      PlanProbes.Read read = PlanProbes.of("```probes\n" + line + "\n```\n");

      assertThat(read.probes()).isEmpty();
      assertThat(read.violations()).singleElement().asString().contains("`" + unbracketed + "`");
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
          "command ./gradlew test | tee out.log",
          "command echo $HOME",
          "command ./a && ./b",
          "command 'unclosed",
          "command exit=300 ./check",
          "command exit=1",
          "ref --all",
          "ref main extra",
          "artifact ../outside.md",
          "artifact /etc/hosts",
          "artifact ~/notes.md",
          "deploy now",
          "command"
        })
    void refusesLineNoProbeKindReads(String line) {
      PlanProbes.Read read = PlanProbes.of("```probes\n" + line + "\n```\n");

      assertThat(read.probes()).isEmpty();
      assertThat(read.violations()).singleElement().asString().contains(line);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"command repo=front exit=1 npm test", "command exit=1 repo=front npm test"})
    void readsTheRepositoryAndTheExitOfCommandInEitherOrder(String line) {
      PlanProbes.Read read = PlanProbes.of("```probes\n" + line + "\n```\n");

      assertThat(read.violations()).isEmpty();
      assertThat(read.probes())
          .containsExactly(Probe.specified(Probe.Kind.COMMAND, "front", List.of("npm", "test"), 1));
    }

    @Test
    void readsQuotedWordWithSpacesAsOneWordWhicheverQuoteGroupsIt() {
      PlanProbes.Read read =
          PlanProbes.of(
              "```probes\ncommand sh -c \"git status\"\ncommand echo 'a b' \"c d\"\n```\n");

      assertThat(read.violations()).isEmpty();
      assertThat(read.probes())
          .containsExactly(
              Probe.specified(Probe.Kind.COMMAND, List.of("sh", "-c", "git status"), 0),
              Probe.specified(Probe.Kind.COMMAND, List.of("echo", "a b", "c d"), 0));
    }

    @Test
    void readsAnExitCodeUpToTheLargestProcessCanGive() {
      PlanProbes.Read read = PlanProbes.of("```probes\ncommand exit=255 ./check\n```\n");

      assertThat(read.probes())
          .containsExactly(Probe.specified(Probe.Kind.COMMAND, List.of("./check"), 255));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"ref main", "ref main2", "command echo 'a' \"b\" c", "command echo 'a' \"b\""})
    void readsLineWhateverItsLengthSoLongAsItsQuotesAreClosed(String line) {
      PlanProbes.Read read = PlanProbes.of("```probes\n" + line + "\n```\n");

      assertThat(read.violations()).isEmpty();
      assertThat(read.probes()).hasSize(1);
    }
  }

  @Nested
  class ProbeBlockBounds {
    @Test
    void readsNothingOutsideTheProbesBlock() {
      PlanProbes.Read read =
          PlanProbes.of("```\ncommand rm -rf build\n```\ncommand ./gradlew test\n");

      assertThat(read.probes()).isEmpty();
      assertThat(read.violations()).isEmpty();
    }

    @Test
    void refusesBlockNeverClosed() {
      PlanProbes.Read read = PlanProbes.of("```probes\nref main\n");

      assertThat(read.violations())
          .singleElement()
          .asString()
          .contains("close the ```probes block");
    }

    @Test
    void refusesMoreProbesThanTheCap() {
      PlanProbes.Read read = PlanProbes.of("```probes\n" + "ref main\n".repeat(11) + "```\n");

      assertThat(read.violations())
          .singleElement()
          .asString()
          .contains("at most 10 probes, not 11");
    }

    @Test
    void acceptsExactlyTheCapOfProbes() {
      PlanProbes.Read read = PlanProbes.of("```probes\n" + "ref main\n".repeat(10) + "```\n");

      assertThat(read.violations()).isEmpty();
      assertThat(read.probes()).hasSize(10);
    }
  }

  @Nested
  class ProbeLineRefusals {
    @ParameterizedTest
    @ValueSource(
        strings = {
          "command repo=front repo=api npm test",
          "command repo=a/b npm test",
          "command repo= npm test",
          "command repo=front",
          "ref repo=front main"
        })
    void refusesCommandWhoseRepositoryIsNoNameOrIsGivenTwice(String line) {
      PlanProbes.Read read = PlanProbes.of("```probes\n" + line + "\n```\n");

      assertThat(read.probes()).isEmpty();
      assertThat(read.violations()).singleElement().asString().contains(line);
    }

    @Test
    void refusesLineWithAnUnclosedDoubleQuote() {
      PlanProbes.Read read = PlanProbes.of("```probes\ncommand echo \"unclosed\n```\n");

      assertThat(read.probes()).isEmpty();
      assertThat(read.violations()).singleElement().asString().contains("command echo \"unclosed");
    }
  }

  @Nested
  class ComposeExecOrder {
    @ParameterizedTest
    @ValueSource(
        strings = {
          "command docker compose exec app ./check",
          "command docker compose -f ci.yml exec -T app ./check",
          "command docker-compose exec app ./check"
        })
    void refusesComposeExecWhenNoComposeUpProbeCameBefore(String line) {
      PlanProbes.Read read = PlanProbes.of("```probes\n" + line + "\n```\n");

      assertThat(read.violations())
          .singleElement()
          .asString()
          .contains(
              line.substring("command ".length()), "list `command docker compose up -d --wait`");
    }

    @Test
    void refusesComposeExecWhenTheComposeUpProbeIsOfAnotherRepository() {
      PlanProbes.Read read =
          PlanProbes.of(
              """
              ```probes
              command repo=api docker compose up -d
              command repo=web docker compose exec app ./check
              ```
              """);

      assertThat(read.violations())
          .singleElement()
          .asString()
          .contains("list `command repo=web docker compose up");
    }

    @Test
    void refusesComposeExecListedBeforeItsComposeUpProbe() {
      PlanProbes.Read read =
          PlanProbes.of(
              """
              ```probes
              command docker compose exec app ./check
              command docker compose up -d
              ```
              """);

      assertThat(read.violations()).hasSize(1);
    }

    @Test
    void acceptsComposeExecAfterTheComposeUpProbeOfTheSameRepository() {
      PlanProbes.Read read =
          PlanProbes.of(
              """
              ```probes
              command repo=web docker compose up -d --wait
              command repo=web docker compose exec app ./check
              ```
              """);

      assertThat(read.violations()).isEmpty();
    }
  }
}
