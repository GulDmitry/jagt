package dev.jagt.gradle.waitreport;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/** One task's wall clock against the time its agent worked and the time the human held its turn. */
record WaitReport(TaskWaitRecord task, AgentActivity agent, Downtimes downtimes, Instant now) {

  List<String> lines() {
    Map<String, long[]> byReason = new TreeMap<>();
    for (TaskWaitRecord.Wait wait : task.waits()) {
      long end = wait.open() ? now.toEpochMilli() : wait.until();
      long[] total = byReason.computeIfAbsent(wait.why(), _ -> new long[2]);
      total[0]++;
      total[1] += end - wait.since() - downtimes.overlap(wait.since(), end);
    }
    long waited = byReason.values().stream().mapToLong(total -> total[1]).sum();
    long wall = now.toEpochMilli() - task.openedAt();
    List<String> lines = new ArrayList<>();
    lines.add("task " + task.id() + " (" + task.alias() + ") at " + now);
    lines.add("wall clock    " + hours(wall));
    lines.add(
        "agent active  "
            + hours(agent.activeMillis())
            + "  (shell "
            + hours(agent.shellMillis())
            + "; model gaps up to 5 min, tool calls up to 30 min; "
            + agent.logsRead()
            + " logs read, "
            + agent.logsMissing()
            + " missing)");
    lines.add("human wait    " + hours(waited));
    byReason.forEach(
        (reason, total) ->
            lines.add("  " + reason + " " + total[0] + " waits  " + hours(total[1])));
    long down = downtimes.overlap(task.openedAt(), now.toEpochMilli());
    lines.add(
        "jagt down     "
            + hours(down)
            + "  ("
            + downtimes.restartsIn(task.openedAt(), now.toEpochMilli())
            + " restarts, "
            + task.freshStarts()
            + " fresh starts)");
    lines.add("unaccounted   " + hours(wall - agent.activeMillis() - waited - down));
    return lines;
  }

  private static String hours(long millis) {
    return String.format(Locale.ROOT, "%.1f h", millis / (double) Duration.ofHours(1).toMillis());
  }
}
