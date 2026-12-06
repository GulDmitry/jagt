package dev.jagt.orchestrator.service.worktree.briefing;

import dev.jagt.orchestrator.task.repo.NewRepo;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

final class BriefingRepos {

  private BriefingRepos() {}

  static String askable(Collection<String> projects, List<NewRepo> repos) {
    List<String> held = repos.stream().map(NewRepo::project).toList();
    List<String> others = projects.stream().filter(key -> !held.contains(key)).toList();
    return others.isEmpty()
        ? "No other project is configured: there is no repository to ask for."
        : "Other projects, by key: "
            + keys(others)
            + ". Their code is reached by asking for one (hard_safety), never by a clone on disk.";
  }

  static String keys(Collection<String> projects) {
    return projects.isEmpty()
        ? "none"
        : projects.stream().map(key -> "`" + key + "`").collect(Collectors.joining(", "));
  }

  static String baseBranches(List<NewRepo> repos) {
    String named = named(repos, repos.size(), NewRepo::baseBranch);
    return repos.size() == 1
        ? "The base branch " + named + " is read-only."
        : "The base branches " + named + " are read-only.";
  }

  static String deployBranches(List<NewRepo> repos) {
    List<NewRepo> deployed =
        repos.stream()
            .filter(repo ->
                repo.config().deployBranch() != null && !repo.config().deployBranch().isBlank())
            .toList();
    String named =
        named(deployed, repos.size(), repo -> Objects.requireNonNull(repo.config().deployBranch()));
    return switch (deployed.size()) {
      case 0 -> "";
      case 1 -> " The deploy branch " + named + " is jagt's `deploy` alone.";
      default -> " The deploy branches " + named + " are jagt's `deploy` alone.";
    };
  }

  static String named(List<NewRepo> repos, int ofTheTask, Function<NewRepo, String> branch) {
    return repos.stream()
        .map(repo ->
            "`" + branch.apply(repo) + "`" + (ofTheTask == 1 ? "" : " (" + repo.project() + ")"))
        .collect(Collectors.joining(", "));
  }

  /**
   * The task's OTHER worktrees, which this agent may edit as well, or a sentence saying there are
   * none.
   */
  static String alsoYours(NewRepo mine, List<NewRepo> repos) {
    String siblings =
        repos.stream()
            .filter(repo -> !repo.project().equals(mine.project()))
            .map(repo ->
                "  - "
                    + repo.project()
                    + ": "
                    + repo.worktreePath()
                    + " (cut from "
                    + repo.baseBranch()
                    + ")")
            .collect(Collectors.joining("\n"));
    return siblings.isBlank()
        ? "- This task works in this repository only."
        : "- This task ALSO works in these worktrees, and you edit them yourself — same task, same"
            + " branch name, one session:\n"
            + siblings
            + "\n  Your instructions and your drafted review replies stay in THIS directory:"
            + " task_context.md and review_replies.md are read from here, never from those.";
  }
}
