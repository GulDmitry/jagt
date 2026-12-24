package dev.jagt.orchestrator.adapter.tracker;

import dev.jagt.orchestrator.adapter.tracker.MarkdownEdits.Box;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.service.ConfigFile.TrackerConfig;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.task.ticket.TrackerWrite;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Writes to the items of the configured Markdown file: the done status checks an item's box, the
 * start status unchecks it, and a comment is quoted at the end of its body.
 */
@Component
@Slf4j
@RequiredArgsConstructor
@ConditionalOnProperty(name = "orchestrator.tracker.workflow", havingValue = FileWorkflow.ID)
class FileTrackerWrites {

  private final ConfigService configService;

  /** Empty where the file holds no item of that key: someone else's to write. */
  Optional<Answer<Boolean>> write(String key, TrackerWrite write) {
    if (write.isEmpty()) {
      return Optional.of(Answer.unavailable());
    }
    Path file = Path.of(String.valueOf(configService.load().tracker().file())).toAbsolutePath();
    try {
      String markdown = Files.readString(file);
      return MarkdownItems.find(MarkdownItems.parse(markdown), key).isEmpty()
          ? Optional.empty()
          : Optional.of(edit(file, markdown, key, write));
    } catch (IOException e) {
      log.atWarn()
          .setMessage("tracker file unwritable")
          .addKeyValue("path", file.toString())
          .addKeyValue("cause", Causes.of(e))
          .addKeyValue("effect", "write failed")
          .setCause(e)
          .log();
      return Optional.of(
          Answer.failed(TokenUsage.NONE, "the tracker file cannot be changed: " + Causes.of(e)));
    }
  }

  private Answer<Boolean> edit(Path file, String markdown, String key, TrackerWrite write)
      throws IOException {
    Optional<Box> box = box(write.transition());
    if (box.isEmpty()) {
      return Answer.failed(
          TokenUsage.NONE,
          "the file knows only the statuses " + stages() + ", not " + write.transition());
    }
    replace(file, MarkdownEdits.edited(markdown, key, box.get(), write.comment()).orElseThrow());
    return new Answer<>(Optional.of(true), TokenUsage.NONE);
  }

  private Optional<Box> box(String transition) {
    TrackerConfig tracker = configService.load().tracker();
    if (transition.isEmpty()) {
      return Optional.of(Box.KEEP);
    }
    if (StageMatch.same(transition, tracker.doneStatus())) {
      return Optional.of(Box.CHECKED);
    }
    return StageMatch.same(transition, tracker.startStatus())
        ? Optional.of(Box.UNCHECKED)
        : Optional.empty();
  }

  private String stages() {
    TrackerConfig tracker = configService.load().tracker();
    return "\"" + tracker.startStatus() + "\" and \"" + tracker.doneStatus() + "\"";
  }

  private static void replace(Path file, String content) throws IOException {
    Path temp = Files.createTempFile(file.getParent(), ".tracker-", ".tmp");
    try {
      Files.writeString(temp, content);
      Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE);
    } finally {
      Files.deleteIfExists(temp);
    }
  }
}
