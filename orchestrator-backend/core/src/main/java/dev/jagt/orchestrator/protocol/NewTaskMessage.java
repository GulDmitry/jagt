package dev.jagt.orchestrator.protocol;

import static dev.jagt.orchestrator.protocol.WireValues.absent;
import static dev.jagt.orchestrator.protocol.WireValues.webLink;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import dev.jagt.orchestrator.protocol.Schema.Need;
import dev.jagt.orchestrator.protocol.message.Message;
import dev.jagt.orchestrator.protocol.message.SessionStart;
import dev.jagt.orchestrator.task.repo.BranchStrategy;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.jspecify.annotations.Nullable;

/** Everything a task needs to exist before any of it has been cut. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record NewTaskMessage(
    String taskId,
    @JsonUnwrapped Placement placement,
    String instructions,
    String title,
    String ticketUrl,
    String mode,
    String why)
    implements Message {

  public static final Schema SCHEMA =
      Schema.of(
              "Create an isolated Git worktree for a task, register it in state.json and start a"
                  + " sub-agent in its own session. Root-session-only.")
          .field(
              "taskId",
              "string",
              Need.REQUIRED,
              "Task id, e.g. ABC-123 — any name git accepts as a branch. It BECOMES"
                  + " the branch name.")
          .field(
              "projectKey",
              "string",
              Need.REQUIRED,
              "Project key from jagt.yml — where the agent's session runs.")
          .texts(
              "alsoProjects",
              Need.OPTIONAL,
              "Further project keys the SAME session works in: one worktree each, one branch name,"
                  + " one review round per repository. For a change that spans repositories (a"
                  + " service and its client); omit for ordinary work.")
          .text(
              "instructions",
              "Optional initial instructions, written to task_context.md in the new" + " worktree.")
          .text("title", "The ticket title, shown on the card while the task is in development.")
          .text(
              "ticketUrl", "Canonical web link to the ticket, which the card's task number opens.")
          .choice(
              "mode",
              SessionStart.MODES,
              Need.OPTIONAL,
              "plan = the agent starts in its planning mode. Default: auto.")
          .choice(
              "branchStrategy",
              BranchStrategy.ids(),
              Need.OPTIONAL,
              "What to do when a branch of this name already"
                  + " exists (a reopened ticket). Default: "
                  + BranchStrategy.FRESH.id()
                  + ".")
          .text(
              "baseBranch",
              "Branch to cut the worktree from and to target with the review request, e.g. a parent"
                  + " feature branch. Must exist on origin. Default: the project's configured"
                  + " baseBranch.")
          .field(WhySentence.FIELD, "string", Need.REQUIRED, WhySentence.DESCRIBES);

  public NewTaskMessage {
    taskId = absent(taskId);
    instructions = absent(instructions);
    title = absent(title);
    ticketUrl = absent(ticketUrl);
    mode = absent(mode);
    why = absent(why);
    placement = placement == null ? new Placement(null, List.of(), null, null) : placement;
  }

  @Override
  public List<Violation> violations(MessageContext context) {
    String projectKey = placement.projectKey();
    List<Violation> found = new ArrayList<>();
    WhySentence.violation(why).ifPresent(found::add);
    if (taskId == null) {
      found.add(new Violation("taskId", "required: it becomes the branch name"));
    }
    if (projectKey == null) {
      found.add(
          new Violation("projectKey", "required: a key from jagt.yml, where the session runs"));
    }
    found.addAll(optionViolations());
    if (projectKey != null && placement.alsoProjects().contains(projectKey)) {
      found.add(
          new Violation(
              "alsoProjects",
              "the further repositories only; "
                  + projectKey
                  + " is already where the session runs"));
    }
    return List.copyOf(found);
  }

  private List<Violation> optionViolations() {
    List<Violation> found = new ArrayList<>();
    if (mode != null && !SessionStart.MODES.contains(lower(mode))) {
      found.add(new Violation("mode", "one of " + SessionStart.MODES + ", or left out"));
    }
    String branchStrategy = placement.branchStrategy();
    if (branchStrategy != null && !BranchStrategy.ids().contains(lower(branchStrategy))) {
      found.add(
          new Violation("branchStrategy", "one of " + BranchStrategy.ids() + ", or left out"));
    }
    if (ticketUrl != null && !webLink(ticketUrl)) {
      found.add(new Violation("ticketUrl", "an http(s) link the human can open, not " + ticketUrl));
    }
    return found;
  }

  private static String lower(String value) {
    return value.strip().toLowerCase(Locale.ROOT);
  }

  public record Placement(
      @Nullable String projectKey,
      List<String> alsoProjects,
      @Nullable String baseBranch,
      @Nullable String branchStrategy) {

    public Placement {
      projectKey = absent(projectKey);
      baseBranch = absent(baseBranch);
      branchStrategy = absent(branchStrategy);
      alsoProjects = alsoProjects == null ? List.of() : List.copyOf(alsoProjects);
    }
  }
}
