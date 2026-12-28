package dev.jagt.gradle.waitreport;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Pairs each tool call of one session log with its result, within 30 min. */
final class ToolCalls {

  private static final long CAP = Duration.ofMinutes(30).toMillis();

  private final Map<String, Call> open = new HashMap<>();
  private final List<Call> ended = new ArrayList<>();

  void observe(Object message, long at) {
    for (Object part : Json.list(Json.at(message, "content"))) {
      String id = Json.text(Json.at(part, "id"));
      Call call = open.remove(Json.text(Json.at(part, "tool_use_id")));
      if (!id.isEmpty()) {
        open.put(id, new Call(Json.text(Json.at(part, "name")), at, at));
      } else if (call != null && at - call.start() <= CAP) {
        ended.add(new Call(call.name(), call.start(), at));
      }
    }
  }

  List<Call> ended() {
    return ended;
  }

  record Call(String name, long start, long end) {}
}
