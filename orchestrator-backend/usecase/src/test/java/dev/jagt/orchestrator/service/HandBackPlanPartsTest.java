package dev.jagt.orchestrator.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.protocol.plan.PlanProbes;
import dev.jagt.orchestrator.service.plan.StackOrder;
import dev.jagt.orchestrator.service.review.Rounds;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.PartRun;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HandBackPlanPartsTest {

  @TempDir private Path root;

  private final HandBack planner =
      new HandBack(
          mock(WorktreeChanges.class),
          mock(Rounds.class),
          mock(ConfigService.class),
          mock(StackOrder.class));

  @Test
  @Tag("scenario:acceptance-probes/a-part-naming-a-repository-the-task-lacks-or-waiting-in-a-cycle")
  void refusesPartNamingRepositoryTheTaskLacks() throws IOException {
    Files.writeString(
        root.resolve("plan.md"),
        """
        ## Acceptance criteria
        - [here] it works

        ## Parts
        - [p1] docs: the guide
        """);

    PlanProbes.Read read =
        planner.planProbes(
            TaskStateBuilder.of("proj", root.toString(), TaskStatus.PLAN_PENDING).build());

    assertThat(read.violations()).singleElement().asString().contains("p1").contains("docs");
  }

  @Test
  void acceptsPartNamingRepositoryOfTheTask() throws IOException {
    Files.writeString(
        root.resolve("plan.md"),
        """
        ## Acceptance criteria
        - [here] it works

        ## Parts
        - [p1] proj: the endpoint
        """);

    PlanProbes.Read read =
        planner.planProbes(
            TaskStateBuilder.of("proj", root.toString(), TaskStatus.PLAN_PENDING).build());

    assertThat(read.violations()).isEmpty();
  }

  @Test
  void keepsProgressOfHeldPartAndDeclaresNewPart() throws IOException {
    Files.writeString(
        root.resolve("plan.md"),
        """
        ## Parts
        - [p1] proj: the endpoint
        - [p2] proj: the page (after: p1)
        """);
    TaskState task =
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.PLAN_PENDING)
            .build()
            .withGate(g ->
                g.withParts(
                    List.of(
                        PartRun.declared("p1", "proj", "the endpoint", List.of())
                            .withEnded(true))));

    List<PartRun> parts = planner.planParts(task);

    assertThat(parts).extracting(PartRun::id).containsExactly("p1", "p2");
    assertThat(parts).extracting(PartRun::ended).containsExactly(true, false);
  }
}
