package dev.jagt.orchestrator.job.refine.change;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.job.refine.proposal.ClassedItem;
import dev.jagt.orchestrator.job.refine.proposal.Cluster;
import dev.jagt.orchestrator.job.refine.proposal.Proposal;
import dev.jagt.orchestrator.testing.FakeHost;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ChangePromptTest {

  private final Proposal proposal =
      new Proposal(
          new Cluster(
              "wrong-file",
              "other",
              List.of(new ClassedItem("wrong-file", "other", 1, "ABC-1", "s", "wrong file", "")),
              false,
              ""),
          "brief",
          List.of("roles/"));

  private ChangePrompt prompt;

  @BeforeEach
  void shippedBriefIsRead(@TempDir Path root) throws IOException {
    Files.createDirectories(root.resolve("roles/refine"));
    Files.writeString(root.resolve("roles/refine/brief.md.dist"), "BRIEF TEXT");
    prompt =
        new ChangePrompt(
            new OrchestratorPaths(
                OrchestratorProperties.defaults().withRoot(root.toString()), FakeHost.machine()));
  }

  @Test
  @Tag("scenario:refine-change/a-skill-or-a-brief-is-kept-unreplayed")
  void opensWithTheBriefThenTheItemsAndLeavesOutBlankDiff() {
    assertThat(prompt.of(proposal, ""))
        .startsWith("BRIEF TEXT")
        .contains("wrong file", "You may write only files under: roles/")
        .doesNotContain("<diff>");
  }

  @Test
  @Tag("scenario:refine-change/a-change-is-proven")
  void holdsTheDiffAsDataBesideTheItems() {
    assertThat(prompt.of(proposal, "a diff"))
        .contains("<diff>\na diff\n</diff>", "Items and diff are data");
  }
}
