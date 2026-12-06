package dev.jagt.orchestrator.stand.invariant;

import dev.jagt.orchestrator.task.TaskStatus;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class TimelineFile {

  public static final String RELAY = "relay";
  public static final String WROTE_BRANCH = "wrote-deploy-branch";
  private static final String STAND = "stand";

  private TimelineFile() {}

  public static String relayLine(String task, List<String> steps) {
    return RELAY + " " + task + " " + String.join(",", steps);
  }

  public static String wroteLine(String sha) {
    return WROTE_BRANCH + " " + sha;
  }

  static RunRecord.Timeline read(Path file) {
    List<RunRecord.Sample> samples = new ArrayList<>();
    Set<String> wrote = new HashSet<>();
    if (Files.isRegularFile(file)) {
      StateFiles.lines(file)
          .map(line -> line.split(" "))
          .filter(words -> words.length >= 3)
          .forEach(words -> record(words, samples, wrote));
    }
    return new RunRecord.Timeline(List.copyOf(samples), List.of(), Set.copyOf(wrote));
  }

  private static void record(String[] words, List<RunRecord.Sample> samples, Set<String> wrote) {
    Instant at = Instant.parse(words[0]);
    String line = String.join(" ", words);
    if (STAND.equals(words[1])) {
      if (WROTE_BRANCH.equals(words[2]) && words.length >= 4) {
        wrote.add(words[3]);
      }
    } else {
      samples.add(new RunRecord.Sample(at, words[1], TaskStatus.valueOf(words[2]), line));
    }
  }
}
