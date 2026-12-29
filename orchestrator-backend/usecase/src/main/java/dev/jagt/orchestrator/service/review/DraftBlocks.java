package dev.jagt.orchestrator.service.review;

import dev.jagt.orchestrator.flow.view.RoundState.DraftedBlock;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.service.worktree.FileIo;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/**
 * The reply blocks a task's drafts file holds, and the ones the host has not yet resolved; the one
 * reader a hand-back, a post and a ship ask which threads hold a block and which were posted.
 */
public final class DraftBlocks {

  private DraftBlocks() {}

  /**
   * The notes the files answer, whoever posted the block or whether anyone did; a task holding
   * several repositories keeps one file per worktree, and every one counts.
   */
  public static Set<String> answeredNotes(TaskState task) {
    return task.repos().stream()
        .filter(repo -> DraftFiles.draftsIn(repo.worktreePath()) != null)
        .flatMap(repo -> read(repo.worktreePath()).stream())
        .map(ReplyBlocks.Block::note)
        .filter(note -> !note.isEmpty())
        .collect(Collectors.toSet());
  }

  /** The notes whose block, as it stands, was posted from the board. */
  public static Set<String> postedNotes(TaskState task) {
    Set<String> posted = DraftFiles.posted(task);
    return read(task).stream()
        .filter(block -> !block.note().isEmpty() && posted.contains(DraftFiles.postedKey(block)))
        .map(ReplyBlocks.Block::note)
        .collect(Collectors.toSet());
  }

  static List<ReplyBlocks.Block> read(TaskState task) {
    return read(task.placement().worktreePath());
  }

  private static List<ReplyBlocks.Block> read(@Nullable String worktree) {
    try {
      return ReplyBlocks.parse(Files.readString(DraftFiles.draftsIn(worktree))).blocks().stream()
          .filter(block -> block.kind() != ReplyBlocks.Kind.REVIEWER)
          .toList();
    } catch (IOException _) {
      return List.of(new ReplyBlocks.Block(ReplyBlocks.Kind.PERSON, "", "", true, ""));
    }
  }

  /**
   * The replies the files hold under a heading that links no thread, such as {@code file:line}: a
   * thread read before any request exists names a hash, so only their number can match it. A
   * reviewer's own block counts, as the session writes its answer under the finding's author.
   */
  public static long unlinkedAnswers(TaskState task) {
    return task.repos().stream()
        .filter(repo -> DraftFiles.draftsIn(repo.worktreePath()) != null)
        .flatMap(repo -> blocksIn(repo.worktreePath()).stream())
        .filter(block -> block.note().isEmpty() && block.posts())
        .count();
  }

  private static List<ReplyBlocks.Block> blocksIn(@Nullable String worktree) {
    Path file = DraftFiles.draftsIn(worktree);
    return file == null
        ? List.of()
        : FileIo.read(file).map(text -> ReplyBlocks.parse(text).blocks()).orElse(List.of());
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
