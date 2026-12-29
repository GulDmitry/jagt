package dev.jagt.orchestrator.command.builtin;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.review.NoteAnchor;
import dev.jagt.orchestrator.port.codehost.review.NoteDraft;
import dev.jagt.orchestrator.port.codehost.review.RequestNote;
import dev.jagt.orchestrator.port.codehost.review.RequestNotes;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.review.ReplyBlocks;
import dev.jagt.orchestrator.service.review.ReviewDrafts;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.observe.Billed;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.review.AiLine;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Posts the pending blocks a human picked, each box's text into its own thread under the acting
 * account. It resolves no thread, pushes no code and leaves the replies file as the session wrote
 * it; a posted block is remembered beside it.
 */
@Component
@RequiredArgsConstructor
@Slf4j
class ReplyPosts {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private final ReviewDrafts drafts;
  private final RequestNotes notes;
  private final ConfigService configService;
  private final StateService state;
  private final Map<String, Boolean> inFlight = new ConcurrentHashMap<>();

  /**
   * The press of Post selected: {@code body} is a JSON object of note number to the text of its
   * box, the blocks the human picked in the Drafted review tab of {@code task}.
   */
  String press(String task, String body) {
    String id = state.canonicalTaskId(task.strip());
    Optional<TaskState> held = state.task(id);
    if (held.isEmpty()) {
      return "no task `" + task.strip() + "`.";
    }
    Map<String, String> picked;
    try {
      picked = JSON.readValue(body, new TypeReference<Map<String, String>>() {});
    } catch (JacksonException e) {
      log.atWarn()
          .setMessage("picked replies unreadable")
          .addKeyValue("cause", Causes.of(e))
          .addKeyValue("effect", "nothing is posted")
          .log();
      return "the picked blocks are not a JSON object of note number to text";
    }
    Posts done = post(held.get(), picked);
    ReplyPostsAudit.record(id, done.posted(), done.failed());
    String failed =
        String.join(
            "; ",
            done.failed().entrySet().stream()
                .map(entry -> "note " + entry.getKey() + ": " + entry.getValue())
                .toList());
    return "posted " + done.posted().size() + (failed.isEmpty() ? "" : "; not posted: " + failed);
  }

  /** {@code texts} maps the note number of each picked block to the text of its box. */
  Posts post(TaskState task, Map<String, String> texts) {
    String worktree = String.valueOf(task.placement().worktreePath());
    if (inFlight.putIfAbsent(worktree, Boolean.TRUE) != null) {
      Map<String, String> refused = new LinkedHashMap<>();
      texts.keySet().forEach(note -> refused.put(note, "a post for this task is still in flight"));
      return new Posts(List.of(), refused);
    }
    try {
      return postPending(task, texts);
    } finally {
      inFlight.remove(worktree);
    }
  }

  private Posts postPending(TaskState task, Map<String, String> texts) {
    Map<String, ReplyBlocks.Block> pending = new LinkedHashMap<>();
    drafts.pendingBlocks(task).stream()
        .filter(block -> !block.note().isEmpty())
        .forEach(block -> pending.putIfAbsent(block.note(), block));
    List<String> posted = new ArrayList<>();
    Map<String, String> failed = new LinkedHashMap<>();
    texts.forEach((note, text) -> {
      String cause = attempt(task, pending.get(note), text);
      if (cause.isEmpty()) {
        posted.add(note);
      } else {
        failed.put(note, cause);
      }
    });
    return new Posts(posted, failed);
  }

  private String attempt(TaskState task, ReplyBlocks.@Nullable Block block, String text) {
    if (block == null) {
      return "no pending block answers that note";
    }
    String refused = refusal(block, text);
    return refused.isEmpty() ? send(task, block, text.strip()) : refused;
  }

  private static String refusal(ReplyBlocks.Block block, String text) {
    if (block.kind() != ReplyBlocks.Kind.PERSON && block.kind() != ReplyBlocks.Kind.BOT) {
      return "a " + block.kind().name().toLowerCase(Locale.ROOT) + " block is never posted";
    }
    return text.isBlank() ? "the reply is empty" : "";
  }

  private String send(TaskState task, ReplyBlocks.Block block, String reply) {
    boolean untouched = reply.equals(block.reply().strip());
    String body =
        untouched && configService.load().codeReview().postReviewRepliesOrDefault()
            ? AiLine.TEXT + "\n\n" + reply
            : reply;
    String cause = "no note " + block.note() + " on the request";
    for (TaskRepo repo : task.repos()) {
      Optional<Answer<String>> answer = replyIn(repo, block.note(), body);
      if (answer.isPresent() && answer.get().facts().isPresent()) {
        remember(task, block);
        return "";
      }
      if (answer.isPresent()) {
        cause = answer.get().failure();
      }
    }
    return cause;
  }

  /** Empty where the repository's request holds no note numbered {@code note}. */
  private Optional<Answer<String>> replyIn(TaskRepo repo, String note, String body) {
    String project = repo.project();
    String request = repo.mrUrl();
    if (project == null || request == null || request.isBlank()) {
      return Optional.empty();
    }
    Billed<List<RequestNote>> read = notes.notes(project, request);
    if (read.facts().isEmpty()) {
      return Optional.of(Answer.failed(read.usage(), read.failure()));
    }
    return read.facts().get().stream()
        .filter(held -> ReplyBlocks.number(held.id()).equals(note))
        .findFirst()
        .map(target ->
            notes.post(project, request, new NoteDraft(body, target.id(), NoteAnchor.NONE)));
  }

  private void remember(TaskState task, ReplyBlocks.Block block) {
    try {
      drafts.markPosted(task, block);
    } catch (IOException e) {
      log.atWarn()
          .setMessage("posted reply not remembered")
          .addKeyValue("note", block.note())
          .addKeyValue("cause", Causes.of(e))
          .addKeyValue("effect", "the block stays pending")
          .log();
    }
  }

  /** {@code posted} are the picked notes that went out; {@code failed} maps a note to its cause. */
  record Posts(List<String> posted, Map<String, String> failed) {}
}
