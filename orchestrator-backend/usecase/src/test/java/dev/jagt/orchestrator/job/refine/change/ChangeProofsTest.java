package dev.jagt.orchestrator.job.refine.change;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.refine.change.ReplayProof.Target;
import dev.jagt.orchestrator.job.refine.proposal.ClassedItem;
import dev.jagt.orchestrator.job.refine.proposal.Cluster;
import dev.jagt.orchestrator.job.refine.proposal.Proposal;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.assistant.RoutingAssistant;
import dev.jagt.orchestrator.port.assistant.RoutingAssistant.ChangeDraft;
import dev.jagt.orchestrator.service.assistant.Assistants;
import dev.jagt.orchestrator.service.git.ReplayCheckouts;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ChangeProofsTest {

  private static final String BASE = "1111111122222222333333334444444455555555";
  private static final String NEWEST = "aaaaaaaabbbbbbbbccccccccddddddddeeeeeeee";

  private final Assistants assistants = mock(Assistants.class);
  private final RoutingAssistant routing = mock(RoutingAssistant.class);
  private final ReplayCheckouts checkouts = mock(ReplayCheckouts.class);
  private final ReplayProof proof = mock(ReplayProof.class);
  private final ChangePrompt prompt = mock(ChangePrompt.class);
  private final ChangeProofs proofs = new ChangeProofs(assistants, checkouts, proof, prompt);
  private final ProjectConfig project = new ProjectConfig("/p", "origin/main", "dev", List.of());
  private final Replay replay = new Replay(List.of("run", "{test}"), 5);
  private final Cluster cluster =
      new Cluster(
          "red-lint",
          "other",
          List.of(
              new ClassedItem("red-lint", "other", 1, "ABC-1", "red", "lint", "oldoldoldold"),
              new ClassedItem("red-lint", "other", 9, "ABC-2", "red", "lint", NEWEST),
              new ClassedItem("red-lint", "other", 10, "ABC-3", "red", "lint", "")),
          false,
          "");
  private final Cluster unreplayed =
      new Cluster(
          "wrong-file",
          "other",
          List.of(new ClassedItem("wrong-file", "other", 1, "ABC-1", "s", "wrong file", "")),
          false,
          "");
  private final Proposal proposal =
      new Proposal(cluster, "check", List.of("fitness.yml", "docs/rules/"));

  @BeforeEach
  void modelWritesFitnessRowByDefault() {
    when(assistants.routing()).thenReturn(routing);
    when(checkouts.baseOf(project, NEWEST)).thenReturn(BASE);
    when(checkouts.diff(any(), any(), any(), anyInt())).thenReturn("a diff");
    when(prompt.of(any(), any())).thenReturn("the prompt");
    when(routing.proposeChange(any(), any()))
        .thenReturn(
            new Answer<>(
                Optional.of(
                    new ChangeDraft(
                        "a row is missing", "GuardTest", Map.of("fitness.yml", "rows"))),
                TokenUsage.NONE));
  }

  @Test
  @Tag("scenario:refine-change/a-change-is-proven")
  void keepsTheChangeTheReplayProvesOnTheNewestItemNamingCommit() {
    when(proof.unproven(
            new Target("proj", project, BASE, NEWEST),
            Map.of("fitness.yml", "rows"),
            "GuardTest",
            replay))
        .thenReturn("");

    Answer<ProvenChange> answer = proofs.of("proj", project, proposal, replay);

    assertThat(answer.facts().get().files()).containsOnlyKeys("fitness.yml");
    assertThat(answer.facts().get().rootCause()).isEqualTo("a row is missing");
    assertThat(answer.facts().get().replay()).isEqualTo("green on 11111111, red on aaaaaaaa");
  }

  @Test
  @Tag("scenario:refine-change/a-change-is-red-on-the-base")
  void failsWithTheReasonTheReplayGives() {
    when(proof.unproven(any(), any(), any(), any()))
        .thenReturn("the change is red on the base too (exit 2)");

    Answer<ProvenChange> answer = proofs.of("proj", project, proposal, replay);

    assertThat(answer.facts()).isEmpty();
    assertThat(answer.failure()).isEqualTo("the change is red on the base too (exit 2)");
  }

  @ParameterizedTest
  @Tag("scenario:refine-change/a-file-is-outside-the-paths")
  @CsvSource({
    "GuardTest,src/Main.java,src/Main.java is outside the paths of the home",
    "GuardTest,docs/rules/../../x.md,docs/rules/../../x.md is outside the paths of the home",
    "GuardTest,../fitness.yml,../fitness.yml is outside the paths of the home",
    "GuardTest,/fitness.yml,/fitness.yml is outside the paths of the home",
    "GuardTest,.,. is outside the paths of the home",
    "Guard; rm -rf x,fitness.yml,the named test is not a class name"
  })
  void failsWithoutReplayWhereTheChangeBreaksTheHomesLimits(
      String test, String file, String failure) {
    when(routing.proposeChange(any(), any()))
        .thenReturn(
            new Answer<>(
                Optional.of(new ChangeDraft("a cause", test, Map.of(file, "x"))), TokenUsage.NONE));

    Answer<ProvenChange> answer = proofs.of("proj", project, proposal, replay);

    assertThat(answer.failure()).isEqualTo(failure);
    verify(proof, never()).unproven(any(), any(), any(), any());
  }

  @Test
  @Tag("scenario:refine-change/no-replay-command-is-set")
  void failsWithoutAskingTheModelWhereNoReplayCommandIsSet() {
    Answer<ProvenChange> answer = proofs.of("proj", project, proposal, new Replay(List.of(), 5));

    assertThat(answer.failure()).isEqualTo("refine.yml names no replay.command");
    verify(routing, never()).proposeChange(any(), any());
  }

  @Test
  @Tag("scenario:refine-change/no-item-names-a-commit")
  void failsWithoutAskingTheModelWhereNoItemNamesCommit() {
    Cluster blank =
        new Cluster(
            "a",
            "other",
            List.of(new ClassedItem("a", "other", 1, "ABC-1", "s", "s", "")),
            false,
            "");

    Answer<ProvenChange> answer =
        proofs.of("proj", project, new Proposal(blank, "check", List.of("fitness.yml")), replay);

    assertThat(answer.failure()).isEqualTo("no item of the class names a commit to replay on");
    verify(routing, never()).proposeChange(any(), any());
  }

  @Test
  @Tag("scenario:refine-change/the-model-gives-no-change")
  void failsWithTheModelsOwnWordWhereItGivesNoChange() {
    when(checkouts.baseOf(project, NEWEST)).thenReturn(BASE);
    when(routing.proposeChange(any(), any()))
        .thenReturn(Answer.failed(TokenUsage.NONE, "no cause found"));

    Answer<ProvenChange> answer = proofs.of("proj", project, proposal, replay);

    assertThat(answer.failure()).isEqualTo("no cause found");
  }

  @Test
  @Tag("scenario:refine-change/a-skill-or-a-brief-is-kept-unreplayed")
  void keepsTheSkillChangeWithNoReplayNoCommitAndNoTestName() {
    when(prompt.of(any(), eq(""))).thenReturn("the skill prompt");
    when(routing.proposeChange("wrong-file", "the skill prompt"))
        .thenReturn(
            new Answer<>(
                Optional.of(
                    new ChangeDraft("a cause", "", Map.of(".claude/skills/x.md", "a rule"))),
                TokenUsage.NONE));

    Answer<ProvenChange> answer =
        proofs.of(
            "proj",
            project,
            new Proposal(unreplayed, "skill", List.of(".claude/skills/")),
            new Replay(List.of(), 5));

    assertThat(answer.facts().get().files()).containsOnlyKeys(".claude/skills/x.md");
    assertThat(answer.facts().get().replay()).startsWith("none: ");
    verify(proof, never()).unproven(any(), any(), any(), any());
    verify(checkouts, never()).diff(any(), any(), any(), anyInt());
  }

  @Test
  @Tag("scenario:refine-change/a-skill-or-a-brief-is-kept-unreplayed")
  void refusesSkillFileOutsideItsPaths() {
    when(prompt.of(any(), eq(""))).thenReturn("the skill prompt");
    when(routing.proposeChange("wrong-file", "the skill prompt"))
        .thenReturn(
            new Answer<>(
                Optional.of(new ChangeDraft("a cause", "", Map.of("src/Main.java", "x"))),
                TokenUsage.NONE));

    Answer<ProvenChange> answer =
        proofs.of(
            "proj",
            project,
            new Proposal(unreplayed, "skill", List.of(".claude/skills/")),
            new Replay(List.of(), 5));

    assertThat(answer.failure()).isEqualTo("src/Main.java is outside the paths of the home");
  }
}
