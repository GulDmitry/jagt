package dev.jagt.orchestrator.job.codereview.request;

import dev.jagt.orchestrator.job.codereview.request.LedgerEntry.Opened;
import dev.jagt.orchestrator.job.codereview.request.LedgerEntry.Posted;
import dev.jagt.orchestrator.port.ShipReadiness;
import dev.jagt.orchestrator.port.host.layout.CodeReviewPaths;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * The requests the code reviewer has met, one append-only file of entries each: a key lives with
 * its entry and survives a restart. A file that cannot be parsed moves aside and the request starts
 * empty. The rows an earlier version kept in one file read as entries until a request is appended
 * to. {@code CodeReviewPanel} alone calls {@link #append}.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ReviewLedger implements ShipReadiness {

  private final CodeReviewPaths codeReview;

  /** What the entries of {@code url} say; nothing where it has none. */
  public synchronized RequestLedger request(String url) {
    Path file = file(url);
    if (Files.isRegularFile(file)) {
      return RequestLedger.of(url, LedgerFile.read(file));
    }
    return legacy().stream()
        .filter(held -> held.url().equals(url))
        .findFirst()
        .orElseGet(() -> RequestLedger.of(url, "", ""));
  }

  /** Every request met: those with a file, and those only the earlier rows name. */
  public synchronized List<RequestLedger> requests() {
    List<RequestLedger> requests = new ArrayList<>();
    for (Path file : files()) {
      List<LedgerEntry> entries = LedgerFile.read(file);
      if (!entries.isEmpty()) {
        requests.add(RequestLedger.of(urlOf(entries), entries));
      }
    }
    List<String> held = requests.stream().map(RequestLedger::url).toList();
    legacy().stream().filter(row -> !held.contains(row.url())).forEach(requests::add);
    return requests;
  }

  /**
   * Appends {@code entry} to the request {@code holder} names. A note whose key is held is refused
   * and false is answered; an {@code Opened} of a request already held is a no-op.
   */
  public synchronized boolean append(Subject holder, LedgerEntry entry) {
    RequestLedger held = request(holder.url());
    if (entry instanceof Posted posted && held.posted(posted.noteKey())) {
      log.atWarn()
          .setMessage("code review note key held")
          .addKeyValue("request", holder.url())
          .addKeyValue("key", posted.noteKey())
          .addKeyValue("effect", "the entry is refused")
          .log();
      return false;
    }
    Path file = file(holder.url());
    boolean fresh = !Files.isRegularFile(file);
    if (entry instanceof Opened && (!fresh || !held.entries().isEmpty())) {
      return true;
    }
    List<LedgerEntry> lines = new ArrayList<>();
    if (fresh) {
      lines.addAll(held.entries());
      if (lines.isEmpty() && !(entry instanceof Opened)) {
        lines.add(new Opened(holder.url(), holder.project(), holder.taskId()));
      }
    }
    lines.add(entry);
    LedgerFile.append(file, lines);
    return true;
  }

  @Override
  public boolean mayShip(String taskId, String diffKey) {
    return request(RequestLedger.treeKey(taskId)).shipMayGo(diffKey, Set.of());
  }

  private Path file(String url) {
    return codeReview.ledgers().resolve(Digests.of(url) + ".jsonl");
  }

  private List<Path> files() {
    Path directory = codeReview.ledgers();
    if (!Files.isDirectory(directory)) {
      return List.of();
    }
    try (Stream<Path> listed = Files.list(directory)) {
      return listed.filter(file -> file.getFileName().toString().endsWith(".jsonl")).toList();
    } catch (IOException unlisted) {
      throw new UncheckedIOException("cannot list " + directory, unlisted);
    }
  }

  private static String urlOf(List<LedgerEntry> entries) {
    return entries.stream()
        .filter(Opened.class::isInstance)
        .map(entry -> ((Opened) entry).url())
        .findFirst()
        .orElse("");
  }

  private List<RequestLedger> legacy() {
    return LegacyLedger.rows(codeReview.ledger());
  }
}
