package dev.jagt.orchestrator.service.worktree.change;

import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.git.Changes;
import dev.jagt.orchestrator.service.git.CommitReads;
import dev.jagt.orchestrator.service.git.DiffReads;
import dev.jagt.orchestrator.service.worktree.change.WorktreeDiffs.DiffRead;
import dev.jagt.orchestrator.service.worktree.change.WorktreeRepos.RepoPlace;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/** A task's changes as one round's prompt quotes them: all since the base, or since a commit. */
@Service
@RequiredArgsConstructor
public class RoundDiffs {

  private static final int STAT_LINES = 60;

  private final ConfigService configService;
  private final DiffReads diffReads;
  private final CommitReads commits;

  /**
   * Each repository's changes since its base, or why they could not be read; past what a prompt
   * quotes, each repository's totals and the whole file diffs that fit its share. A repository
   * whose commit {@code judged} names, still an ancestor of its HEAD, gives only the changes since
   * that commit, then its whole diff's stat.
   */
  DiffRead diffRead(TaskState task, Map<String, String> judged) {
    List<Object> parts = new ArrayList<>();
    List<String> failures = new ArrayList<>();
    StringBuilder stats = new StringBuilder();
    for (TaskRepo repo : WorktreeRepos.placed(task)) {
      parts.add(
          WorktreeRepos.readOrFailure(
              configService,
              task,
              repo,
              here -> quotedSince(here, judged.get(here.project()), stats),
              failure -> {
                failures.add(failure);
                return "# " + repo.project() + "\njagt could not read it: " + failure + "\n";
              }));
    }
    String whole =
        stats.isEmpty() ? "" : "The whole diff since the base, per repository:\n" + stats;
    return new DiffRead(QuotedDiff.fit(parts) + whole, String.join("; ", failures));
  }

  /** Each repository's HEAD, by project; a repository git cannot read is left out. */
  Map<String, String> heads(TaskState task) {
    Map<String, String> heads = new LinkedHashMap<>();
    for (TaskRepo repo : WorktreeRepos.placed(task)) {
      WorktreeRepos.readOrFailure(
          configService,
          task,
          repo,
          here -> {
            heads.put(here.project(), commits.head(here.projectPath(), here.worktree()));
            return true;
          },
          _ -> false);
    }
    return heads;
  }

  private QuotedDiff quotedSince(RepoPlace here, @Nullable String judged, StringBuilder stats) {
    Optional<Changes> since =
        judged == null
            ? Optional.empty()
            : commits.changesSince(here.projectPath(), here.worktree(), judged, DiffReads.MAX_READ);
    if (since.isEmpty()) {
      return new QuotedDiff(
          here.project(),
          diffReads.changesSince(
              here.projectPath(), here.worktree(), here.base(), DiffReads.MAX_READ));
    }
    stats
        .append("# ")
        .append(here.project())
        .append('\n')
        .append(
            QuotedDiff.capped(
                diffReads.statSince(here.projectPath(), here.worktree(), here.base()), STAT_LINES));
    return new QuotedDiff(
        here.project() + " since the last reviewed round, commit " + judged, since.get());
  }
}
