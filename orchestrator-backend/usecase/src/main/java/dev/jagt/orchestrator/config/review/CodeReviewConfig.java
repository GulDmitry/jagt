package dev.jagt.orchestrator.config.review;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import lombok.AccessLevel;
import lombok.With;
import org.jspecify.annotations.Nullable;

@JsonIgnoreProperties(ignoreUnknown = true)
@With
public record CodeReviewConfig(
    @Nullable String mrTitlePattern,
    @Nullable Boolean postReviewReplies,
    @JsonProperty("reviewReplyAuthors") @Nullable List<String> replyAuthors,
    @With(AccessLevel.NONE) @Nullable List<String> reviewBots) {

  public static CodeReviewConfig defaults() {
    return new CodeReviewConfig(null, null, null, null);
  }

  /** Accounts that are bots on every project, beside the host's own word. */
  public List<String> reviewBotsOrEmpty() {
    return reviewBots == null ? List.of() : reviewBots;
  }

  public String mrTitlePatternOrDefault() {
    return mrTitlePattern == null || mrTitlePattern.isBlank() ? "{ticket} {title}" : mrTitlePattern;
  }

  /**
   * Whether a ship posts EVERY drafted reply. False under an author filter, which leaves the rest.
   */
  public boolean shipPostsEveryDraft() {
    return postReviewRepliesOrDefault() && reviewReplyAuthorsOrEmpty().isEmpty();
  }

  /** False: drafted replies stay in the worktree for the human, and only code is pushed. */
  public boolean postReviewRepliesOrDefault() {
    return postReviewReplies == null || postReviewReplies;
  }

  /**
   * When non-empty, replies are posted ONLY to threads whose author matches one of these
   * (case-insensitive substring). Empty = every thread.
   */
  public List<String> reviewReplyAuthorsOrEmpty() {
    return replyAuthors == null ? List.of() : replyAuthors;
  }
}
