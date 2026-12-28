package dev.jagt.orchestrator.adapter.tracker;

import dev.jagt.orchestrator.port.TrackerWorkflow;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.task.text.Outside;
import dev.jagt.orchestrator.task.ticket.TicketFacts;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** A Markdown file's items: unchecked reads as the start stage, checked as the done one. */
@Component
@ConditionalOnProperty(name = "orchestrator.tracker.workflow", havingValue = FileWorkflow.ID)
@RequiredArgsConstructor
@Slf4j
public class FileWorkflow implements TrackerWorkflow {

  static final String ID = "file";

  private final ConfigService configService;

  @Override
  public String id() {
    return ID;
  }

  @Override
  public boolean isItemKey(@Nullable String name) {
    return name != null && MarkdownItems.KEY.matcher(name).matches();
  }

  /** The file driver lists the file whole, so no query is phrased. */
  @Override
  public String candidateQuery() {
    return "";
  }

  /** No MCP server holds a file's items, so the session gets the item's text itself. */
  @Override
  public String detailsHint(TicketFacts facts) {
    try {
      return MarkdownItems.find(
              MarkdownItems.parse(Files.readString(file(configService))), facts.key())
          .map(item -> "Its text: " + Outside.fence("ticket text", item.text()) + " Then work.")
          .orElseGet(() -> TrackerWorkflow.super.detailsHint(facts));
    } catch (IOException e) {
      log.atWarn()
          .setMessage("tracker file unreadable")
          .addKeyValue("cause", Causes.of(e))
          .addKeyValue("effect", "the session is told to read the item through an MCP server")
          .setCause(e)
          .log();
      return TrackerWorkflow.super.detailsHint(facts);
    }
  }

  /** The one place the configured file's path is resolved. */
  static Path file(ConfigService configService) {
    String configured = configService.load().tracker().file();
    return Path.of(configured == null ? "" : configured).toAbsolutePath().normalize();
  }

  @Override
  public boolean startsWork(TicketFacts facts) {
    return StageMatch.same(facts.trackerStatus(), configService.load().tracker().startStatus());
  }

  @Override
  public boolean closesWork(TicketFacts facts) {
    return StageMatch.same(facts.trackerStatus(), configService.load().tracker().doneStatus());
  }
}
