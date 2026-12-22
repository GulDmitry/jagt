package dev.jagt.orchestrator.service.worktree.briefing;

import dev.jagt.orchestrator.service.log.ReadBounds;
import dev.jagt.orchestrator.task.repo.NewRepo;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

final class BriefingRepos {

  private static final int OTHER_PROJECTS = 50;

  private BriefingRepos() {}

  static String askable(Map<String, ProjectConfig> projects, List<NewRepo> repos) {
    List<String> held = repos.stream().map(NewRepo::project).toList();
    List<Map.Entry<String, ProjectConfig>> unheld =
        projects.entrySet().stream().filter(project -> !held.contains(project.getKey())).toList();
    String others =
        unheld.stream()
                .limit(OTHER_PROJECTS)
                .map(project -> "\n  - " + described(project.getKey(), project.getValue()))
                .collect(Collectors.joining())
            + (unheld.size() > OTHER_PROJECTS
                ? "\n  - … " + (unheld.size() - OTHER_PROJECTS) + " more projects"
                : "");
    return others.isEmpty()
        ? "No other project is configured: there is no repository to ask for."
        : "Other projects, with where each is read:"
            + others
            + "\n  Read any of them through git on its base branch (grep, show, log, ls-tree),"
            + " never a checkout or a write there; a project your change touches is asked for"
            + " with needsProject.";
  }

  private static String described(String key, ProjectConfig project) {
    String about = project.about();
    return "`"
        + key
        + "` — "
        + (about == null || about.isBlank() ? "" : ReadBounds.description(about) + ", ")
        + "read at "
        + project.path()
        + " on "
        + project.baseBranch();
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
