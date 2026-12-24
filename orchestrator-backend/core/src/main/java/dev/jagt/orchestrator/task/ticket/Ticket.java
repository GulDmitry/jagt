package dev.jagt.orchestrator.task.ticket;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.Builder;
import org.jspecify.annotations.Nullable;

/** What the task was opened for, and the verbs its human keeps from it. */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
@Builder(toBuilder = true)
public record Ticket(
    @Nullable String alias,
    @Nullable String title,
    @Nullable String ticketUrl,
    // Null = the project's configured baseBranch, so a config change still reaches the task.
    @Nullable String baseBranch,
    // Null for a task stored before it was recorded: read as a human's.
    @Nullable ActionOrigin openedBy,
    // The tracker's own issue type; null where the tracker has none or the task predates it.
    @Nullable String trackerType,
    // Each configured event's write, drafted or sent: the record is what makes it happen once.
    @JsonInclude(JsonInclude.Include.NON_EMPTY) List<TrackerPost> trackerPosts,
    // The ids of the verbs the human withholds from this task, sorted; empty by default.
    @JsonInclude(JsonInclude.Include.NON_EMPTY) List<String> withheld) {

  public Ticket {
    trackerPosts = trackerPosts == null ? List.of() : List.copyOf(trackerPosts);
    withheld = withheld == null ? List.of() : List.copyOf(withheld);
  }

  public boolean withholds(String actionId) {
    return withheld.contains(actionId);
  }

  public Ticket withWithheld(String actionId, boolean on) {
    Stream<String> kept = withheld.stream().filter(id -> !id.equals(actionId));
    Stream<String> added = on ? Stream.of(actionId) : Stream.empty();
    return toBuilder().withheld(Stream.concat(kept, added).sorted().toList()).build();
  }

  /** The task's own base branch, or the project default when it has none (null or blank). */
  public String baseBranchOr(String projectDefault) {
    return baseBranch == null || baseBranch.isBlank() ? projectDefault : baseBranch;
  }

  public Ticket withBaseBranch(String branch) {
    return toBuilder().baseBranch(branch).build();
  }

  /** Whether the event has a post, drafted or sent. */
  public boolean hasPost(TrackerEvent event) {
    return trackerPosts.stream().anyMatch(post -> post.event() == event);
  }

  /** Whether a post waits for a person's approval. */
  public boolean hasDraft() {
    return trackerPosts.stream().anyMatch(post -> post.state() == TrackerPost.State.DRAFT);
  }

  /** What the drafts waiting for a person would write, one entry per event. */
  public String drafts() {
    return trackerPosts.stream()
        .filter(post -> post.state() == TrackerPost.State.DRAFT)
        .map(TrackerPost::reading)
        .collect(Collectors.joining("; "));
  }

  /** Adds {@code post} unless its event already has one. */
  public Ticket withPost(TrackerPost post) {
    if (hasPost(post.event())) {
      return this;
    }
    List<TrackerPost> posts = new ArrayList<>(trackerPosts);
    posts.add(post);
    return toBuilder().trackerPosts(posts).build();
  }

  /** The post of {@code event} moved to {@code state}. */
  public Ticket withPostState(TrackerEvent event, TrackerPost.State state) {
    return toBuilder()
        .trackerPosts(
            trackerPosts.stream()
                .map(post -> post.event() == event ? post.withState(state) : post)
                .toList())
        .build();
  }

  @JsonIgnore
  public boolean openedOutside() {
    return openedBy != null && openedBy.outside();
  }
}
