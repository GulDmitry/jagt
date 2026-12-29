package dev.jagt.orchestrator.command.builtin;

import dev.jagt.orchestrator.service.OneLine;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;

/** What one press of Post selected did, a line per picked note and one for the press. */
@Slf4j
final class ReplyPostsAudit {

  private static final String PATH = "board";

  private ReplyPostsAudit() {}

  static void record(String task, List<String> posted, Map<String, String> failed) {
    posted.forEach(note ->
        log.atInfo()
            .setMessage("picked reply posted")
            .addKeyValue("task", task)
            .addKeyValue("note", note)
            .addKeyValue("path", PATH)
            .log());
    failed.forEach((note, cause) ->
        log.atWarn()
            .setMessage("picked reply post failed")
            .addKeyValue("task", task)
            .addKeyValue("note", note)
            .addKeyValue("path", PATH)
            .addKeyValue("cause", OneLine.clipped(cause))
            .addKeyValue("effect", "the block stays pending")
            .log());
    log.atInfo()
        .setMessage("picked replies done")
        .addKeyValue("task", task)
        .addKeyValue("path", PATH)
        .addKeyValue("posted", posted.size())
        .addKeyValue("failed", failed.size())
        .log();
  }
}
