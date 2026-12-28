package dev.jagt.orchestrator.service.review;

import dev.jagt.orchestrator.service.ThreadAuthors;
import dev.jagt.orchestrator.service.log.KeptRecords;
import dev.jagt.orchestrator.service.round.RoundSource;
import dev.jagt.orchestrator.task.TaskState;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Re-reads the author kind of every reply block drafted as {@code unknown}: the host could not say
 * when the round wrote it, and the file keeps that word until someone asks again.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class UnknownAuthors {

  private static final Pattern UNKNOWN = Pattern.compile("(?m)^Author: unknown[ \\t]+([^\\n]*)$");

  private final ThreadAuthors authors;

  public void relabel(String taskId, TaskState task) {
    Path file = DraftFiles.draftsIn(task.placement().worktreePath());
    if (file == null || !Files.isRegularFile(file)) {
      return;
    }
    try {
      String text = Files.readString(file);
      String relabelled =
          ReplyBlocks.BLOCK
              .matcher(text)
              .replaceAll(block -> Matcher.quoteReplacement(block(taskId, task, block.group())));
      if (!relabelled.equals(text)) {
        KeptRecords.write(file, relabelled).orThrow("cannot write " + file);
      }
    } catch (IOException | UncheckedIOException e) {
      log.atWarn()
          .setMessage("reply blocks unrelabelled")
          .addKeyValue("task", taskId)
          .addKeyValue("cause", e.toString())
          .addKeyValue("effect", "blocks of kind unknown stay as drafted")
          .log();
    }
  }

  private String block(String taskId, TaskState task, String block) {
    Matcher unknown = UNKNOWN.matcher(block);
    if (!unknown.find()) {
      return block;
    }
    String link = block.substring(3, block.indexOf('\n')).strip();
    String line =
        authors
            .lines(
                taskId,
                RoundSource.REQUEST,
                String.join(",", task.placement().requests()),
                List.of(link + "\n" + unknown.group(1) + ":"))
            .getFirst();
    return line.startsWith("Author: unknown")
        ? block
        : block.substring(0, unknown.start()) + line + block.substring(unknown.end());
  }
}
