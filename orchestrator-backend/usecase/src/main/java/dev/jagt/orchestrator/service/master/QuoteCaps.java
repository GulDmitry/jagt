package dev.jagt.orchestrator.service.master;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.util.ArrayList;
import java.util.List;

/** A quote grows with the task unless cut; every cut names what it left out. */
final class QuoteCaps {

  static final int REPOS = 20;

  private QuoteCaps() {}

  static List<String> worktrees(TaskState task) {
    return first(task.repos().stream().map(TaskRepo::worktreePath).toList(), REPOS);
  }

  static String head(String text, int max) {
    return text.length() <= max
        ? text
        : text.substring(0, max) + "\n… " + (text.length() - max) + " more characters cut";
  }

  static List<String> first(List<String> items, int max) {
    if (items.size() <= max) {
      return items;
    }
    List<String> kept = new ArrayList<>(items.subList(0, max));
    kept.add("… " + (items.size() - max) + " more of " + items.size());
    return kept;
  }
}
