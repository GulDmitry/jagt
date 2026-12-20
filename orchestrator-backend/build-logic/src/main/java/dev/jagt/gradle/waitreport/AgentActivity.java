package dev.jagt.gradle.waitreport;

import groovy.json.JsonSlurper;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/** The time an agent worked, from its session logs: gaps up to 5 min, tool calls up to 30. */
record AgentActivity(long activeMillis, long shellMillis, int logsRead, int logsMissing) {

  private static final long IDLE = Duration.ofMinutes(5).toMillis();
  private static final String SHELL = "Bash";

  static AgentActivity of(List<Path> logs) {
    List<long[]> active = new ArrayList<>();
    List<long[]> shell = new ArrayList<>();
    int missing = 0;
    for (Path log : logs) {
      if (Files.isRegularFile(log)) {
        read(log, active, shell);
      } else {
        missing++;
      }
    }
    return new AgentActivity(union(active), union(shell), logs.size() - missing, missing);
  }

  private static void read(Path log, List<long[]> active, List<long[]> shell) {
    ToolCalls calls = new ToolCalls();
    long previous = 0;
    try (Stream<String> lines = Files.lines(log).filter(AgentActivity::isTurn)) {
      for (String line : (Iterable<String>) lines::iterator) {
        Object event = new JsonSlurper().parseText(line);
        long at = Instant.parse(Json.text(Json.at(event, "timestamp"))).toEpochMilli();
        if (previous != 0 && at > previous && at - previous <= IDLE) {
          active.add(new long[] {previous, at});
        }
        previous = at;
        calls.observe(Json.at(event, "message"), at);
      }
    } catch (IOException e) {
      throw new UncheckedIOException("cannot read " + log, e);
    }
    for (ToolCalls.Call call : calls.ended()) {
      active.add(new long[] {call.start(), call.end()});
      if (SHELL.equals(call.name())) {
        shell.add(new long[] {call.start(), call.end()});
      }
    }
  }

  private static boolean isTurn(String line) {
    return line.contains("\"timestamp\"")
        && (line.contains("\"type\":\"assistant\"") || line.contains("\"type\":\"user\""));
  }

  private static long union(List<long[]> spans) {
    spans.sort(Comparator.comparingLong(span -> span[0]));
    long total = 0;
    long end = Long.MIN_VALUE;
    for (long[] span : spans) {
      total += Math.max(0, span[1] - Math.max(span[0], end));
      end = Math.max(end, span[1]);
    }
    return total;
  }
}
