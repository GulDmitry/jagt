package dev.jagt.orchestrator.stand.realwork;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.jagt.orchestrator.stand.StandFailure;
import dev.jagt.orchestrator.stand.realwork.RealWorkCase.Arrival;
import dev.jagt.orchestrator.stand.realwork.RealWorkCase.Expectation;
import dev.jagt.orchestrator.stand.realwork.RealWorkCase.Host;
import dev.jagt.orchestrator.stand.realwork.RealWorkCase.Track;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class RealWorkCorpusTest {

  @Test
  void everyShippedCaseParses() {
    List<RealWorkCase> cases = RealWorkCorpus.shipped().cases();

    assertThat(cases).hasSize(121);
  }

  @Test
  void everyShippedCaseNamesAnExistingRequirementOrGap() {
    Path specs = Path.of(System.getProperty("stand.repo", "../..")).resolve("openspec/specs");

    List<String> unowed = RealWorkCorpus.shipped().unowed(specs);

    assertThat(unowed).isEmpty();
  }

  @Test
  void readsCaseWithItsFamilyArrivalExpectationAndWhatOwesIt() {
    RealWorkCorpus corpus =
        RealWorkCorpus.parse(
            """
            # B. Contradictory tickets

            ## B5
            track: server
            projects: shelf-api, shelf-client
            ticket: ABC-42 — loan period 21 days
            ticket: ABC-43 — loan period 10 days
            body: Members ask for longer loans.
            event: both tickets open within the same hour
            must: the second to deploy asks
            human: keep 21
            end: the first DEPLOYED
            spec: task-flow: A stalled deploy conflict is the human's
            gap: two tickets contradicting each other
            """);

    assertThat(corpus.cases())
        .containsExactly(
            new RealWorkCase(
                "B5",
                "Contradictory tickets",
                Track.SERVER,
                List.of(ExampleProject.SHELF_API, ExampleProject.SHELF_CLIENT),
                new Arrival(
                    List.of("ABC-42 — loan period 21 days", "ABC-43 — loan period 10 days"),
                    "Members ask for longer loans.",
                    "both tickets open within the same hour"),
                new Expectation(
                    "the second to deploy asks", "keep 21", "the first DEPLOYED", "", ""),
                Host.COMMAND,
                List.of(
                    new Owed("task-flow", "A stalled deploy conflict is the human's"),
                    new Owed("gap", "two tickets contradicting each other"))));
  }

  @Test
  void caseOfNoProjectWorksNone() {
    RealWorkCorpus corpus =
        RealWorkCorpus.parse(
            """
            # U. Foreign tickets
            ## U3
            track: both
            projects: none
            ticket: ABC-42 — renew the office contract
            must: intake starts nothing
            end: no task
            gap: nothing routes it
            """);

    assertThat(corpus.cases().getFirst().projects()).isEmpty();
  }

  @Test
  void caseNamingGitlabHostReadsItsRequestsThroughTheStandsGlab() {
    RealWorkCorpus corpus =
        RealWorkCorpus.parse(
            """
            # H. Flaky CI
            ## H6
            track: server
            host: gitlab
            projects: none
            event: red child pipeline
            must: the round names the job
            end: relayed
            gap: card
            """);

    assertThat(corpus.cases().getFirst().host()).isEqualTo(Host.GITLAB);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "# A. K\n## A1\ntrack: both\nhost: svn\nprojects: none\nevent: k\nmust: s\nend: o\ngap: g",
        "## A1\ntrack: both\nprojects: none\nevent: kill\nmust: stop\nend: off\ngap: card",
        "# A. Kin\n## A1\nprojects: none\nevent: kill\nmust: stop\nend: off\ngap: card",
        "# A. Kin\n## A1\ntrack: sky\nprojects: none\nevent: kill\nmust: stop\nend: off\ngap: card",
        "# A. Kin\n## A1\ntrack: both\nevent: kill\nmust: stop\nend: off\ngap: card",
        "# A. Kin\n## A1\ntrack: both\nprojects: web\nevent: kill\nmust: stop\nend: off\ngap: card",
        "# A. Kin\n## A1\ntrack: both\nprojects: none\nmust: stop\nend: off\ngap: card",
        "# A. Kin\n## A1\ntrack: both\nprojects: none\nevent: kill\nend: off\ngap: card",
        "# A. Kin\n## A1\ntrack: both\nprojects: none\nevent: kill\nmust: stop\ngap: card",
        "# A. Kin\n## A1\ntrack: both\nprojects: none\nevent: kill\nmust: stop\nend: off",
        "# A. Kin\n## A1\ntrack: both\nprojects: none\nevent: kill\nmust: stop\nend: off\nspec: Do",
        """
        # A. Kin
        ## A1
        track: both
        projects: none
        event: kill
        must: stop
        end: off
        gap: card
        owner: me
        """,
        """
        # A. Kin
        ## A1
        track: both
        projects: none
        event: kill
        must: stop
        end: off
        gap: card
        ## A1
        track: both
        projects: none
        event: kill
        must: stop
        end: off
        gap: card
        """
      })
  void refusesCaseThatIsIncompleteUnknownOrWrittenTwice(String text) {
    assertThatThrownBy(() -> RealWorkCorpus.parse(text)).isInstanceOf(StandFailure.class);
  }

  @Test
  void namesCaseWhoseRequirementNoSpecHolds(@TempDir Path specs) throws IOException {
    Files.createDirectories(specs.resolve("attention"));
    Files.writeString(
        specs.resolve("attention/spec.md"), "### Requirement: A question is reported first\n");
    RealWorkCorpus corpus =
        RealWorkCorpus.parse(
            """
            # A. Family
            ## A1
            track: both
            projects: none
            event: a kill
            must: stop
            end: stopped
            spec: attention: A question is reported first
            spec: attention: A question is reported last
            gap: a card for it
            """);

    List<String> unowed = corpus.unowed(specs);

    assertThat(unowed).containsExactly("A1 attention: A question is reported last");
  }

  @Test
  void findsTheCaseOfTheNamedId() {
    RealWorkCorpus corpus =
        RealWorkCorpus.parse(
            """
            # A. Family
            ## A1
            track: both
            projects: none
            event: a kill
            must: stop
            end: stopped
            gap: a card for it
            ## A2
            track: both
            projects: none
            event: a restart
            must: resume
            end: resumed
            gap: a card for it
            """);

    RealWorkCase found = corpus.caseNamed("A2");

    assertThat(found.id()).isEqualTo("A2");
  }

  @Test
  void refusesAnIdNoCaseHolds() {
    RealWorkCorpus corpus = RealWorkCorpus.parse("");

    assertThatThrownBy(() -> corpus.caseNamed("A1"))
        .isInstanceOf(StandFailure.class)
        .hasMessageContaining("A1");
  }
}
