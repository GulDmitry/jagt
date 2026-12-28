package dev.jagt.orchestrator.job.refine;

import static dev.jagt.orchestrator.job.refine.TestRefineSettingsBuilder.refineSettings;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.refine.ProposalDrafts.Draft;
import dev.jagt.orchestrator.job.refine.RefineSettings.Settings;
import dev.jagt.orchestrator.job.refine.change.ChangeProofs;
import dev.jagt.orchestrator.job.refine.change.ProvenChange;
import dev.jagt.orchestrator.job.refine.change.Replay;
import dev.jagt.orchestrator.job.refine.proposal.ClassedItem;
import dev.jagt.orchestrator.job.refine.proposal.Cluster;
import dev.jagt.orchestrator.job.refine.proposal.Proposal;
import dev.jagt.orchestrator.job.refine.proposal.Removal;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ProposalDraftsTest {

  private final Cluster cluster =
      new Cluster(
          "stops-ci-loop",
          "other",
          List.of(
              new ClassedItem("stops-ci-loop", "other", 0, "ABC-1", "stops", "ci loop one", ""),
              new ClassedItem("stops-ci-loop", "other", 1000, "ABC-2", "stops", "ci loop two", "")),
          true,
          "");
  private final ConfigService configService = mock(ConfigService.class);
  private final ChangeProofs proofs = mock(ChangeProofs.class);
  private final ProposalDrafts drafts = new ProposalDrafts(configService, proofs);
  private final Settings named =
      refineSettings()
          .withProject("proj")
          .withReplay(new Replay(List.of("run", "{test}"), 30))
          .build();

  @Test
  @Tag("scenario:refine-requests/a-recurred-class-is-due")
  void draftsOneDecisionRecordUnderTheHomesFolderWithItsItems() {
    Draft draft =
        drafts
            .of(named, new Proposal(cluster, "architecture", List.of("docs/decisions")))
            .facts()
            .get();

    assertThat(draft.files()).containsOnlyKeys("docs/decisions/refine-stops-ci-loop.md");
    assertThat(draft.files().values().iterator().next())
        .contains("Proposed by jagt's refine role")
        .contains("1970-01-01T00:00:00Z, ABC-1: ci loop one")
        .contains("1970-01-01T00:00:01Z, ABC-2: ci loop two")
        .contains("Unknown: no model has named it yet");
  }

  @Test
  @Tag("scenario:refine-requests/the-description-names-the-evidence")
  void describesTheClassItsKindItsHomeAndOneLinePerItem() {
    Draft draft =
        drafts
            .of(named, new Proposal(cluster, "architecture", List.of("docs/decisions/")))
            .facts()
            .get();

    assertThat(draft.description())
        .contains("Class: stops-ci-loop", "Kind: other", "Home: architecture", "Replay: none")
        .contains("ABC-1: ci loop one", "ABC-2: ci loop two");
  }

  @Test
  @Tag("scenario:refine-requests/the-description-names-the-rejection")
  void namesTheHumansReasonWhereTheClassWasRejectedBefore() {
    Cluster rejected =
        new Cluster(cluster.key(), cluster.kind(), cluster.items(), false, "too broad");

    Draft draft =
        drafts
            .of(named, new Proposal(rejected, "architecture", List.of("docs/decisions/")))
            .facts()
            .get();

    assertThat(draft.description()).contains("Rejected before: too broad");
    assertThat(
            drafts
                .of(named, new Proposal(cluster, "architecture", List.of("docs/decisions/")))
                .facts()
                .get()
                .description())
        .doesNotContain("Rejected before");
  }

  @Test
  @Tag("scenario:refine-requests/a-removal-is-proposed")
  void draftsOneDecisionRecordNamingTheFixAndTheDaysNoItemMatched() {
    Draft draft =
        drafts.removal(
            new Removal("stops-ci-loop", "https://host.invalid/r/0"), "docs/decisions", 180);

    assertThat(draft.files()).containsOnlyKeys("docs/decisions/refine-remove-stops-ci-loop.md");
    assertThat(draft.files().values().iterator().next())
        .contains("Proposed by jagt's refine role", "Fix: https://host.invalid/r/0")
        .doesNotContain("Root cause");
    assertThat(draft.description())
        .contains("Class: stops-ci-loop", "no item of the class for 180 days");
  }

  @Test
  @Tag("scenario:refine-change/a-change-is-proven")
  void draftsTheProvenChangeWithItsCauseAndItsReplay() {
    ProjectConfig project = new ProjectConfig("/p", "origin/main", "dev", List.of());
    when(configService.load())
        .thenReturn(ConfigFile.defaults().withProjects(Map.of("proj", project)));
    Proposal proposal = new Proposal(cluster, "check", List.of("fitness.yml"));
    when(proofs.of("proj", project, proposal, named.replay()))
        .thenReturn(
            new Answer<>(
                Optional.of(
                    new ProvenChange(
                        "a row is missing",
                        Map.of("fitness.yml", "rows"),
                        "green on 1111aaaa, red on 2222bbbb")),
                TokenUsage.NONE));

    Draft draft = drafts.of(named, proposal).facts().get();

    assertThat(draft.files()).containsExactly(Map.entry("fitness.yml", "rows"));
    assertThat(draft.description())
        .contains("Home: check", "Root cause: a row is missing")
        .contains("Replay: green on 1111aaaa, red on 2222bbbb");
  }

  @Test
  @Tag("scenario:refine-change/an-unproven-change-opens-no-request")
  void draftsNothingWhereTheReplayDoesNotProveTheChange() {
    ProjectConfig project = new ProjectConfig("/p", "origin/main", "dev", List.of());
    when(configService.load())
        .thenReturn(ConfigFile.defaults().withProjects(Map.of("proj", project)));
    when(proofs.of(any(), any(), any(), any()))
        .thenReturn(Answer.failed(TokenUsage.NONE, "the change is red on the base too"));

    Answer<Draft> draft = drafts.of(named, new Proposal(cluster, "rule", List.of("docs/rules/")));

    assertThat(draft.facts()).isEmpty();
    assertThat(draft.failure()).isEqualTo("the change is red on the base too");
  }
}
