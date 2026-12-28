package dev.jagt.orchestrator.job.codereview.request;

import dev.jagt.orchestrator.job.codereview.request.LedgerEntry.Ended;
import dev.jagt.orchestrator.job.codereview.request.LedgerEntry.Opened;
import dev.jagt.orchestrator.job.codereview.request.LedgerEntry.Posted;
import dev.jagt.orchestrator.job.codereview.request.LedgerEntry.Read;
import dev.jagt.orchestrator.job.codereview.request.LedgerEntry.Signalled;
import dev.jagt.orchestrator.job.codereview.request.LedgerEntry.Spent;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import tools.jackson.core.JacksonException;

/**
 * The ledger as one file of mutable rows once stored it, read as entries: a row's heads are {@code
 * Read} entries, its keys and its answers {@code Posted} ones.
 */
final class LegacyLedger {

  private static final String ANSWER = "answer:";

  private LegacyLedger() {}

  /** The row's entries in the order the family reads them. */
  static List<LedgerEntry> entries(Row row) {
    List<LedgerEntry> entries = new ArrayList<>();
    entries.add(new Opened(row.url(), row.project(), row.taskId()));
    row.heads().forEach(head -> entries.add(new Read(head, Read.Coverage.REVIEWED)));
    row.keys().forEach(key -> entries.add(new Posted("", key)));
    row.signals()
        .answers()
        .forEach((thread, count) -> {
          for (int each = 1; each <= count; each++) {
            entries.add(new Posted(thread, ANSWER + thread + ":" + each));
          }
        });
    row.signals().counts().forEach((note, counts) -> entries.add(new Signalled(note, counts)));
    if (row.signals().costUsd() > 0) {
      entries.add(new Spent(row.signals().costUsd()));
    }
    if (row.ended()) {
      entries.add(new Ended("ended before the entries were kept"));
    }
    return entries;
  }

  /** The requests the rows of {@code file} hold; none where it is absent or unparsed. */
  static List<RequestLedger> rows(Path file) {
    if (!Files.isRegularFile(file)) {
      return List.of();
    }
    try {
      return Stream.of(LedgerFile.MAPPER.readValue(Files.readString(file), Row[].class))
          .map(row -> RequestLedger.of(row.url(), entries(row)))
          .toList();
    } catch (IOException unreadable) {
      throw new UncheckedIOException("cannot read " + file, unreadable);
    } catch (JacksonException unparsed) {
      LedgerFile.aside(file, unparsed);
      return List.of();
    }
  }

  /** What the code reviewer kept of one request before the ledger held entries. */
  record Row(
      String url,
      String project,
      String taskId,
      List<String> heads,
      List<String> keys,
      Signals signals,
      boolean ended) {

    Row {
      heads = List.copyOf(heads);
      keys = List.copyOf(keys);
    }

    /** The answers given per thread, the last counts read per note and the spend. */
    record Signals(Map<String, Integer> answers, Map<String, String> counts, double costUsd) {

      Signals {
        answers = Map.copyOf(answers);
        counts = Map.copyOf(counts);
      }
    }
  }
}
