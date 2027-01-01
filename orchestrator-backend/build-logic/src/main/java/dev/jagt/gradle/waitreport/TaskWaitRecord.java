package dev.jagt.gradle.waitreport;

import groovy.json.JsonSlurper;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.NoSuchElementException;

/** What state.json holds about one task: its opening, its human waits, its session logs. */
record TaskWaitRecord(
    String id, String alias, long openedAt, long freshStarts, List<Wait> waits, List<Path> logs) {

  static TaskWaitRecord read(Path state, String idOrAlias) {
    Object tasks = Json.at(parse(state), "tasks");
    for (Object key : Json.keys(tasks)) {
      Object task = Json.at(tasks, Json.text(key));
      if (Json.text(key).equals(idOrAlias) || Json.text(Json.at(task, "alias")).equals(idOrAlias)) {
        return of(Json.text(key), task);
      }
    }
    throw new NoSuchElementException("no task " + idOrAlias + " in " + state.getFileName());
  }

  private static TaskWaitRecord of(String id, Object task) {
    List<Wait> waits =
        Json.list(Json.at(task, "waits")).stream()
            .map(
                wait ->
                    new Wait(
                        Json.text(Json.at(wait, "why")),
                        Json.number(Json.at(wait, "since")),
                        Json.number(Json.at(wait, "until"))))
            .toList();
    List<Path> logs =
        Json.keys(Json.at(Json.at(task, "agentSpend"), "marks")).stream()
            .map(log -> Path.of(Json.text(log)))
            .toList();
    List<?> history = Json.list(Json.at(task, "history"));
    long openedAt = history.isEmpty() ? 0 : Json.number(Json.at(history.getFirst(), "at"));
    long freshStarts = Json.number(Json.at(Json.at(task, "session"), "generation"));
    return new TaskWaitRecord(
        id, Json.text(Json.at(task, "alias")), openedAt, freshStarts, waits, logs);
  }

  private static Object parse(Path state) {
    try {
      return new JsonSlurper().parseText(Files.readString(state));
    } catch (IOException e) {
      throw new UncheckedIOException("cannot read " + state, e);
    }
  }

  record Wait(String why, long since, long until) {

    boolean open() {
      return until == 0;
    }
  }
}
