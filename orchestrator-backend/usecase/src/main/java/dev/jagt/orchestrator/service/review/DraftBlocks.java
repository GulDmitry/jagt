package dev.jagt.orchestrator.service.review;

import dev.jagt.orchestrator.flow.view.RoundState.DraftedBlock;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.io.IOException;
import java.nio.file.Files;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** The reply blocks a task's drafts file holds, and the ones the host has not yet resolved. */
final class DraftBlocks {

  private DraftBlocks() {}

  static List<ReplyBlocks.Block> read(TaskState task) {
    try {
      return ReplyBlocks.parse(
              Files.readString(DraftFiles.draftsIn(task.placement().worktreePath())))
          .blocks()
          .stream()
          .filter(block -> block.kind() != ReplyBlocks.Kind.REVIEWER)
          .toList();
    } catch (IOException _) {
      return List.of(new ReplyBlocks.Block(ReplyBlocks.Kind.PERSON, "", "", true, ""));
    }
  }

  /**
   * What the board's tab shows a box for: a person's or bot's reply to a thread, not yet posted
   * from the board. The host is not asked, so a thread it resolved still shows and a post names it.
   */
  static List<DraftedBlock> postable(TaskState task) {
    Set<String> posted = DraftFiles.posted(task);
    return read(task).stream()
        .filter(block -> block.posts() && !block.note().isEmpty())
        .filter(block -> block.kind() != ReplyBlocks.Kind.UNKNOWN)
        .filter(block -> !posted.contains(DraftFiles.postedKey(block)))
        .map(block -> new DraftedBlock(block.note(), block.author(), block.reply()))
        .toList();
  }

  static List<ReplyBlocks.Block> awaiting(
      TaskState task, List<ReplyBlocks.Block> blocks, CodeHost codeHost) {
    Set<String> resolved =
        blocks.stream().anyMatch(block -> block.posts() && !block.note().isEmpty())
            ? resolvedNotes(task, codeHost)
            : Set.of();
    Set<String> posted = DraftFiles.posted(task);
    return blocks.stream()
        .filter(block -> DraftFiles.awaiting(block, resolved))
        .filter(block -> !posted.contains(DraftFiles.postedKey(block)))
        .toList();
  }

  /** What the host positively reports resolved; a request it cannot read adds nothing. */
  private static Set<String> resolvedNotes(TaskState task, CodeHost codeHost) {
    Set<String> resolved = new HashSet<>();
    for (TaskRepo repo : task.repos()) {
      String project = repo.project();
      String request = repo.mrUrl();
      if (project != null
          && request != null
          && !request.isBlank()
          && codeHost.resolvedNotes(project, request) instanceof Reading.Read<List<String>> read) {
        read.value().stream().map(ReplyBlocks::number).forEach(resolved::add);
      }
    }
    return resolved;
  }
}
