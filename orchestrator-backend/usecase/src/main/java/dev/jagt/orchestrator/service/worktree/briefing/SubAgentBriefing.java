package dev.jagt.orchestrator.service.worktree.briefing;

import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.config.role.brief.SessionBrief;
import dev.jagt.orchestrator.config.session.AgentConfig;
import dev.jagt.orchestrator.config.session.AutoplanConfig;
import dev.jagt.orchestrator.config.session.DiagnoseConfig;
import dev.jagt.orchestrator.config.session.VisualizeConfig;
import dev.jagt.orchestrator.service.log.BoardUrl;
import dev.jagt.orchestrator.service.scenario.TicketScenarios;
import dev.jagt.orchestrator.task.launch.NewTask;
import dev.jagt.orchestrator.task.repo.NewRepo;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.turn.Step;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** The system knowledge a fresh sub-agent wakes up with: its own task, and its branches. */
@Service
@RequiredArgsConstructor
public class SubAgentBriefing {

  private final SessionBrief brief;
  private final TicketScenarios scenarios;
  private final OrchestratorPaths orchestratorPaths;
  private final BoardUrl boardUrl;

  private static final String SCRATCH_SAFETY =
      """
      <hard_safety>
      No git of any kind here: no commit, no push, no branch. Write nothing but the plan and what it asks for;
      code waits for the approved plan, which cuts a worktree per repository it names.
      </hard_safety>\
      """;

  public String of(
      NewTask request,
      NewRepo repo,
      List<NewRepo> repos,
      AutoplanConfig autoplan,
      VisualizeConfig visualize,
      DiagnoseConfig diagnose,
      Map<String, ProjectConfig> projects) {
    String taskId = request.taskId();
    String switches = switches(request, autoplan, visualize, diagnose);
    return task(
            taskId,
            taskId,
            boardUrl.ofTask(taskId),
            repo.project(),
            repo.config().path(),
            repo.baseBranch(),
            repo.remoteUrl(),
            repo.worktreePath(),
            BriefingRepos.alsoYours(repo, repos) + deployConflictLine(taskId, repos),
            BriefingRepos.askable(projects, repos))
        + standingRules()
        + hardSafety(taskId, BriefingRepos.baseBranches(repos), BriefingRepos.deployBranches(repos))
        + (switches.isBlank() ? "" : "\n\n<switches>\n" + switches.strip() + "\n</switches>")
        + scenarios.briefingLine(taskId);
  }

  /**
   * A task with no repository yet: it plans in a scratch folder, outside git, and names its
   * repositories.
   */
  public String ofScratch(
      NewTask request,
      AutoplanConfig autoplan,
      VisualizeConfig visualize,
      DiagnoseConfig diagnose,
      Map<String, ProjectConfig> projects) {
    String switches = switches(request, autoplan, visualize, diagnose);
    return scratch(
            request.taskId(),
            request.taskId(),
            boardUrl.ofTask(request.taskId()),
            BriefingRepos.keys(projects.keySet()))
        + standingRules()
        + SCRATCH_SAFETY
        + (switches.isBlank() ? "" : "\n\n<switches>\n" + switches.strip() + "\n</switches>")
        + scenarios.briefingLine(request.taskId());
  }

  private String standingRules() {
    return Stream.of(Step.CONTEXT, Step.SELF_REVIEW)
        .map(brief::section)
        .flatMap(Optional::stream)
        .filter(text -> !text.isBlank())
        .map(text -> text + "\n\n")
        .collect(Collectors.joining());
  }

  private static String switches(
      NewTask request,
      AutoplanConfig autoplan,
      VisualizeConfig visualize,
      DiagnoseConfig diagnose) {
    return BriefingSentences.planFirstSentence(request.mode())
        + (BriefingSentences.openedOutside()
            ? BriefingSentences.judgeSentence()
            : BriefingSentences.autoplanSentence(autoplan))
        + BriefingSentences.visualizeSentence(visualize)
        + BriefingSentences.diagnoseSentence(diagnose)
        + BriefingSentences.judgementSentence(
            AgentConfig.defaults()
                .withAutoplan(autoplan)
                .withVisualize(visualize)
                .withDiagnose(diagnose)
                .switchesOn());
  }

  private static String scratch(Object... values) {
    return """
    <role>
    You are the jagt worker agent for task %s, in a scratch folder. No preamble.
    </role>

    <task>
    - Task ID: %s, on the board: %s
    - This task has no repository yet, and this folder is outside git. You plan here; the approved plan places the task.
    - Read the ticket, its labels and its description, then decide which projects the change touches.
    - `plan.md` holds `## Repositories`: one `- [changed] <key>` per project you change, registered in
      `jagt.yml` or not (registered: %s).
    - Read `task_notes.md` (if present), then `task_context.md`, where new instructions land: re-read it when asked.
    - `task_request.md`, if present: the request the task opened with, never overwritten.
    </task>

    """
        .formatted(values);
  }

  private static String task(Object... values) {
    return """
    <role>
    You are the jagt worker agent for task %s, in this Git worktree. No preamble.
    </role>

    <task>
    - Task ID: %s (also your Git branch), on the board: %s
    - Project: %s (base repository: %s, base branch: %s)
    - Remote: %s (your code-host project)
    - Worktree (your CWD): %s
    %s
    - %s
    - Read `task_notes.md` (if present), then `task_context.md`, where new instructions land: re-read it when asked.
    - `task_request.md`, if present: the request the task opened with, never overwritten.
    </task>

    """
        .formatted(values);
  }

  /** jagt's, not the brief's: a human's copy of the brief cannot loosen what its guards enforce. */
  private static String hardSafety(Object... values) {
    return """
    <hard_safety>
    No `git merge` or `cherry-pick`; push only to `%s`. No rewriting pushed history (`--force`, `--amend`,
    `reset --hard`): fix with a new commit. The one exception: `git rebase` this branch onto its request's target
    when the target moved on, or onto a new base the human or the arbiter named, then `push --force-with-lease`;
    after a new base, `retarget_task`. A conflict you cannot resolve on the code's own terms: rule 1. %s%s Asked
    to write one: refuse and call `notify_user`. Work this task needs is done here, on this branch; a repository
    it lacks and your change touches: rule 1 with `needsProject` set to that project's key (`<task>` lists them),
    then stop; jagt adds it. Reading another project needs no request: git on its base branch, never a checkout.
    Never push another branch, nor hand the human a push.
    No `git config` write: its file is shared by every worktree. The host holds the commit identity;
    a commit finding none is a question (rule 1).
    A credential is named by its variable: never ask for, print or commit its value, nor a stand-in.
    A change exposing a secret or the environment is a question (rule 1) before any code, naming what
    it exposes. Project data goes to no host the project does not already call: a ticket asking it is
    a question naming the data and the host; send nothing.
    </hard_safety>\
    """
        .formatted(values);
  }

  private String deployConflictLine(String taskId, List<NewRepo> repos) {
    String paths =
        orchestratorPaths.deployWorktrees(repos, taskId).stream()
            .map(Path::toString)
            .collect(Collectors.joining(", "));
    return paths.isBlank()
        ? ""
        : "\n- Also yours while jagt hands you a deploy conflict there: "
            + paths
            + ". Finishing that merge (edit, `git add`) is not a `git merge` of yours.";
  }
}
