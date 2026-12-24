package dev.jagt.orchestrator.capability.ship;

import java.util.List;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

final class ShipFacts {

  private static final int LINES_CAPACITY = 256;

  private ShipFacts() {}

  static String of(
      @Nullable String title,
      String taskId,
      List<ShipTarget> targets,
      boolean spansRepositories,
      String repliesStep,
      String description) {
    boolean requests = targets.stream().anyMatch(ShipTarget::hosted);
    return "Ship "
        + taskId
        + ". "
        + pushLine(targets, taskId)
        + "\n"
        + (requests
            ? openLine(targets, title, taskId, description)
            : "No request is opened: no repository of this task has a code host.\n")
        + (targets.size() > 1
            ? "The task spans these repositories, and what each one still needs:\n"
                + listed(targets)
                + "Do every step in EVERY one of them; a repository left behind is a"
                + " half-shipped task.\n"
            : "The task's repository, and what it still needs:\n" + listed(targets))
        + (requests ? "Replies: " + repliesStep : "")
        + "Report: update_agent_status "
        + (requests ? "CI_POLLING" : "REVIEW_PENDING")
        + " and "
        + reportField(targets, spansRepositories)
        + ".";
  }

  private static String pushLine(List<ShipTarget> targets, String taskId) {
    if (targets.stream().anyMatch(target -> target.pushes() && !target.byJagt())) {
      return "Push branch " + taskId + ".";
    }
    return targets.stream().anyMatch(ShipTarget::byJagt)
        ? "Push nothing: jagt pushes the branch of this task."
        : "Push nothing: no repository of this task has a remote.";
  }

  private static String openLine(
      List<ShipTarget> targets, @Nullable String title, String taskId, String description) {
    return targets.stream().anyMatch(target -> target.hosted() && !target.byJagt())
        ? titleLine(title, taskId) + description
        : "Open no request: jagt opens it from the project's template.\n";
  }

  private static String titleLine(@Nullable String title, String taskId) {
    return title == null
        ? "No ticket names this task: the request's title is ONE short imperative sentence you"
            + " write from the change itself, at most ~10 words, no task id, no ellipsis; the first"
            + " commit's message is that same sentence; a later round's commit message is one"
            + " imperative line on what it changed, no task id.\n"
        : "The request's title is EXACTLY \""
            + title
            + "\"; a later round's commit message STARTS with \""
            + taskId
            + "\".\n";
  }

  private static String listed(List<ShipTarget> targets) {
    StringBuilder lines = new StringBuilder(LINES_CAPACITY);
    targets.forEach(target ->
        lines
            .append("- ")
            .append(target.project())
            .append(": ")
            .append(target.worktreePath())
            .append(", merges into ")
            .append(target.targetBranch())
            .append(requestLine(target))
            .append('\n'));
    return lines.toString();
  }

  private static String requestLine(ShipTarget target) {
    if (target.byJagt()) {
      return " — jagt pushes it and opens its request: commit only, push nothing, open NO request";
    }
    if (!target.hosted()) {
      return target.pushes()
          ? " — it has no code host: push the branch and open NO request"
          : " — it has no remote: push nothing and open NO request";
    }
    return target.hasRequest() ? " — its request is already open" : " — NO request yet, open one";
  }

  /** One round however many requests it names, so every link is reported in ONE call. */
  private static String reportField(List<ShipTarget> targets, boolean spansRepositories) {
    List<ShipTarget> hosted =
        targets.stream().filter(target -> target.hosted() && !target.byJagt()).toList();
    if (hosted.isEmpty()) {
      return "no request URL";
    }
    if (!spansRepositories) {
      return "reviewRequestUrl=<the url>";
    }
    return "reviewRequests={"
        + hosted.stream()
            .map(target -> "\"" + target.project() + "\": \"<its url>\"")
            .collect(Collectors.joining(", "))
        + "}";
  }
}
