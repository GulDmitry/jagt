package dev.jagt.orchestrator.service.review;

import dev.jagt.orchestrator.flow.HandOverStatuses;
import dev.jagt.orchestrator.service.ConfigFile.CodeReviewConfig;
import dev.jagt.orchestrator.service.log.KeptRecords;
import dev.jagt.orchestrator.service.worktree.FileIo;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Writing;
import dev.jagt.orchestrator.task.plan.Artifact;
import dev.jagt.orchestrator.task.turn.Turn;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/** The replies file of a task's worktree, and what its age and its authors say about it. */
final class DraftFiles {

  private DraftFiles() {}

  /**
   * Announced where a ship would still send it, and wherever no ship ever will, whatever the
   * status. {@code status} is the one the task is being MOVED to, which is not always the one it
   * still carries.
   */
  static boolean pending(TaskState task, TaskStatus status, CodeReviewConfig config) {
    boolean postsEveryDraft = config.shipPostsEveryDraft();
    if (postsEveryDraft && !HandOverStatuses.handsBack(status)) {
      return false;
    }
    Path file = draftsIn(task.placement().worktreePath());
    return file != null && Files.isRegularFile(file) && !spent(file, task, postsEveryDraft);
  }

  /** When the replies file was last written; 0 where there is none or its time cannot be read. */
  static long writtenAt(TaskState task) {
    Path file = draftsIn(task.placement().worktreePath());
    try {
      return file != null && Files.isRegularFile(file)
          ? Files.getLastModifiedTime(file).toMillis()
          : 0;
    } catch (IOException _) {
      return 0;
    }
  }

  /** A timestamp that cannot be read leaves the file announced: whoever opens it loses nothing. */
  static boolean spent(Path file, TaskState task, boolean postsEveryDraft) {
    if (!postsEveryDraft) {
      return false;
    }
    try {
      return Files.getLastModifiedTime(file).toMillis() < task.round().mrCreatedAt();
    } catch (IOException _) {
      return false;
    }
  }

  /** A block with no reply is none; one whose thread the host reports resolved is answered. */
  static boolean awaiting(ReplyBlocks.Block block, Set<String> resolved) {
    return block.posts() && (block.note().isEmpty() || !resolved.contains(block.note()));
  }

  static boolean postedByShip(ReplyBlocks.Block block, CodeReviewConfig config) {
    String author = block.author().toLowerCase(Locale.ROOT);
    return config.postReviewRepliesOrDefault()
        && (config.reviewReplyAuthorsOrEmpty().isEmpty()
            || config.reviewReplyAuthorsOrEmpty().stream()
                .anyMatch(wanted -> author.contains(wanted.toLowerCase(Locale.ROOT))));
  }

  static @Nullable Path draftsIn(@Nullable String worktree) {
    return worktree == null || worktree.isBlank()
        ? null
        : Path.of(worktree).resolve(Artifact.REPLIES.fileName());
  }

  /**
   * The key of a block a human posted from the board: its thread's note and the digest of the reply
   * drafted, so a later round's reply to the same thread is a new block.
   */
  static String postedKey(ReplyBlocks.Block block) {
    return block.note() + "@" + Turn.digestOf(block.reply());
  }

  /**
   * What was posted from the board, kept beside the replies file so that file stays the session's.
   */
  static Set<String> posted(TaskState task) {
    Path file = postedIn(task.placement().worktreePath());
    return file == null
        ? Set.of()
        : FileIo.read(file)
            .map(text -> new HashSet<>(text.lines().toList()))
            .orElseGet(HashSet::new);
  }

  static void markPosted(TaskState task, ReplyBlocks.Block block) throws IOException {
    Path file = postedIn(task.placement().worktreePath());
    if (file == null) {
      throw new IOException("the task has no worktree");
    }
    if (KeptRecords.append(file, postedKey(block) + "\n")
        instanceof Writing.Unwritten(String cause)) {
      throw new IOException(cause);
    }
  }

  private static @Nullable Path postedIn(@Nullable String worktree) {
    return worktree == null || worktree.isBlank()
        ? null
        : Path.of(worktree).resolve(".jagt").resolve("posted_replies");
  }
}
