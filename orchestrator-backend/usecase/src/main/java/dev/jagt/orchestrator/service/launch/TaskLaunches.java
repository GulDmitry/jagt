package dev.jagt.orchestrator.service.launch;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.service.NewTaskWorktrees;
import dev.jagt.orchestrator.service.TaskProvisioning;
import dev.jagt.orchestrator.task.launch.LaunchRequest;
import dev.jagt.orchestrator.task.launch.Launched;
import dev.jagt.orchestrator.task.launch.NewTask;
import dev.jagt.orchestrator.task.repo.BranchStrategy;
import dev.jagt.orchestrator.task.text.Outside;
import dev.jagt.orchestrator.task.ticket.TicketFacts;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * A launch whose projects are already resolved: a ticket's, created only from that item's own
 * facts, or a written line's. {@code chosen} is null where no human named a project.
 */
@Service
@RequiredArgsConstructor
public class TaskLaunches {

  /** A ticket titles a card in a line; a task somebody typed gets the same room and no more. */
  private static final int TITLE_MAX = 80;

  private final TaskProvisioning provisioning;
  private final NewTaskWorktrees worktrees;
  private final TicketPlacement placement;
  private final WrittenTaskNames names;

  public Launched ticket(LaunchRequest request, @Nullable List<String> chosen) {
    // The read answers with the canonical key, which is what names the branch and the worktree.
    return refusedForExistingBranch(request, chosen)
        .orElseGet(
            () -> launched(request, placement.read(Objects.requireNonNull(request.ref())), chosen));
  }

  /**
   * The same launch with the item's facts already read and PAID FOR. Intake reads them to decide
   * the item may be started at all, and paying a second time for the one answer is a cost jagt need
   * not carry.
   */
  public Launched ticket(
      LaunchRequest request, @Nullable List<String> chosen, Answer<TicketFacts> read) {
    LaunchRequest settled =
        request.strategy() != null || chosen == null
            ? request
            : request.withStrategy(
                worktrees
                    .strategyForExisting(Objects.requireNonNull(request.ref()), chosen.getFirst())
                    .id());
    return refusedForExistingBranch(settled, chosen)
        .orElseGet(() -> launched(settled, read, chosen));
  }

  /**
   * A task that plans before it has a repository: the item's own checks, no project and no router.
   */
  public Launched unplaced(LaunchRequest request) {
    if (request.ref() == null) {
      return written(request, List.of());
    }
    Answer<TicketFacts> read = placement.read(request.ref());
    return switch (placement.unplaced(request.ref(), read)) {
      case null -> throw new IllegalArgumentException("placement.unplaced");
      case TicketPlacement.Refused refused -> Launched.refused(refused.message());
      case TicketPlacement.Placed placed -> created(request, placed, null, read);
    };
  }

  /**
   * A task nobody filed: the human's own words are its instructions, and their gist names its
   * branch, since a task IS its branch and no tracker handed this one a key.
   */
  public Launched written(LaunchRequest request, List<String> projects) {
    String written = Objects.requireNonNull(request.notes());
    WrittenTaskNames.Named named = names.name(written);
    if (named.name() == null) {
      return Launched.refused(
          Launched.Reason.NO_BRANCH_NAME, "error: nothing in that line can name a branch");
    }
    String taskId = worktrees.freeTaskName(named.name(), projects);
    String result =
        provisioning.initializeTask(
            newTask(taskId, projects, written, request).title(titleOf(written)).build());
    names.charge(taskId, named.spent());
    return Launched.created(taskId, result);
  }

  /**
   * Warns before a task is started that would only collide later; empty where nothing is in the
   * way.
   */
  private Optional<Launched> refusedForExistingBranch(
      LaunchRequest request, @Nullable List<String> chosen) {
    String ref = request.ref();
    if (!placement.namesAnItem(ref)
        || BranchStrategy.of(request.strategy()) != BranchStrategy.FRESH) {
      return Optional.empty();
    }
    String existing =
        worktrees.existingBranchProject(
            Objects.requireNonNull(ref), chosen == null ? List.of() : chosen);
    return existing == null
        ? Optional.empty()
        : Optional.of(
            Launched.refused(
                Launched.Reason.BRANCH_EXISTS,
                "branch '"
                    + ref
                    + "' already exists in "
                    + existing
                    + " (previous run of this ticket). Say which: "
                    + choice(BranchStrategy.RECREATE)
                    + ", or "
                    + choice(BranchStrategy.RESUME)
                    + "."));
  }

  private Launched launched(
      LaunchRequest request, Answer<TicketFacts> read, @Nullable List<String> chosen) {
    return switch (placement.place(Objects.requireNonNull(request.ref()), read, chosen)) {
      case null -> throw new IllegalArgumentException("placement.place");
      case TicketPlacement.Refused refused -> Launched.refused(refused.message());
      case TicketPlacement.Placed placed -> created(request, placed, chosen, read);
    };
  }

  private Launched created(
      LaunchRequest request,
      TicketPlacement.Placed placed,
      @Nullable List<String> chosen,
      Answer<TicketFacts> read) {
    TicketFacts f = placed.facts();
    String instructions =
        withNotes(
            "Implement "
                + f.key()
                + " — "
                + Outside.fence("ticket title", f.title())
                + ". Read it via your issue-tracker MCP for full details, then work.",
            request.notes());
    String result =
        provisioning.initializeTask(
            newTask(f.key(), placed.projects(), instructions, request)
                .title(f.title())
                .ticketUrl(f.url())
                .build());
    placement.created(f.key(), chosen, read.usage());
    return Launched.created(f.key(), result);
  }

  /** The card's own words for a task no tracker titled. */
  private static String titleOf(String written) {
    String head = written.strip().lines().findFirst().orElse("").strip();
    return head.length() <= TITLE_MAX ? head : head.substring(0, TITLE_MAX).strip() + "…";
  }

  private static NewTask.NewTaskBuilder newTask(
      String taskId, List<String> projectKeys, String instructions, LaunchRequest request) {
    NewTask.NewTaskBuilder builder =
        projectKeys.isEmpty()
            ? NewTask.unplacedBuilder(taskId)
            : NewTask.builder(taskId, projectKeys.get(0))
                .alsoIn(projectKeys.subList(1, projectKeys.size()));
    return builder
        .instructions(instructions)
        .mode(request.mode())
        .branchStrategy(request.strategy())
        .baseBranch(request.baseBranch());
  }

  private static String withNotes(String instructions, @Nullable String notes) {
    return notes == null || notes.isBlank()
        ? instructions
        : instructions + "\n\nAdditional instructions from the human:\n" + notes;
  }

  private static String choice(BranchStrategy strategy) {
    return strategy.id() + " (" + strategy.hint() + ")";
  }
}
