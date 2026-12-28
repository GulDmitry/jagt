package dev.jagt.orchestrator.service.review;

import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigFile.CodeReviewConfig;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.Turn;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Whether a task is carrying answers a human still has to see. Presence alone cannot say: the file
 * outlives the round it was written in. It will NOT remove the file — "posted, file not cleaned up"
 * and "never posted" are the same bytes on disk, and announcing nothing is recoverable where
 * unlinking is not.
 */
@Service
@RequiredArgsConstructor
public class ReviewDrafts {

  private final ConfigService configService;
  private final CodeHost codeHost;

  /** The same for a caller with no configuration in hand. */
  public boolean pending(TaskState task, TaskStatus status) {
    return DraftFiles.pending(task, status, configService.load().codeReview());
  }

  /**
   * Answered by a ship that has already happened: the drafts are older than the round now open.
   * Never true by age where the answers are not jagt's to spend. A file whose every block is
   * resolved or has no reply is spent either way.
   */
  public boolean spent(TaskState task) {
    Path file = DraftFiles.draftsIn(task.placement().worktreePath());
    return file != null
        && Files.isRegularFile(file)
        && (DraftFiles.spent(file, task, postsEveryDraft()) || answered(task));
  }

  /**
   * Drafts the human reads, posts or ends: a block no ship posts, or a person's reply the Master
   * may not post unasked. The code reviewer's blocks are no draft.
   */
  public boolean heldForHuman(TaskState task) {
    return pendingBlocks(task).stream().anyMatch(this::heldForHuman);
  }

  private boolean heldForHuman(ReplyBlocks.Block block) {
    ConfigFile file = configService.load();
    CodeReviewConfig config = file.codeReview();
    return switch (block.kind()) {
      case REVIEWER -> false;
      case UNKNOWN -> true;
      case BOT -> !DraftFiles.postedByShip(block, config);
      case PERSON -> !DraftFiles.postedByShip(block, config) || !file.arbiter().mayReply();
    };
  }

  /**
   * Replies written and not yet spent by a ship; a blank file, and a file of the code reviewer's
   * blocks alone, hold none.
   */
  public boolean drafted(TaskState task) {
    return !pendingBlocks(task).isEmpty();
  }

  private boolean answered(TaskState task) {
    List<ReplyBlocks.Block> drafts = DraftBlocks.read(task);
    return !drafts.isEmpty() && DraftBlocks.awaiting(task, drafts, codeHost).isEmpty();
  }

  /** The blocks a human may still post: written this round, not resolved, not posted. */
  public List<ReplyBlocks.Block> pendingBlocks(TaskState task) {
    Path file = DraftFiles.draftsIn(task.placement().worktreePath());
    return file == null
            || !Files.isRegularFile(file)
            || DraftFiles.spent(file, task, postsEveryDraft())
        ? List.of()
        : DraftBlocks.awaiting(task, DraftBlocks.read(task), codeHost);
  }

  /**
   * What a ship would send of the drafts: their digest while {@link #drafted} holds, none
   * otherwise.
   */
  public Optional<String> unspentDigest(TaskState task) {
    if (!drafted(task)) {
      return Optional.empty();
    }
    try {
      return Optional.of(
          Turn.digestOf(Files.readString(DraftFiles.draftsIn(task.placement().worktreePath()))));
    } catch (IOException _) {
      return Optional.of("unreadable");
    }
  }

  private boolean postsEveryDraft() {
    return configService.load().codeReview().shipPostsEveryDraft();
  }

  /** Remembers that a human posted {@code block}, so it is no longer pending. */
  public void markPosted(TaskState task, ReplyBlocks.Block block) throws IOException {
    DraftFiles.markPosted(task, block);
  }
}
