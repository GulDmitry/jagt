package dev.jagt.orchestrator.job.refine.proposal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.jagt.orchestrator.port.host.Layout;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

class ClassLedgerTest {

  @TempDir private Path data;

  private final ClassedItem first = new ClassedItem("a", "other", 1, "ABC-1", "stops", "s", "");
  private final ClassedItem second = new ClassedItem("b", "data", 2, "ABC-2", "stops", "t", "");

  @Test
  void keepsEveryItemUnderItsClassAndReadsThemAllBack() {
    ClassLedger ledger = new ClassLedger(new JsonMapper(), new Layout(data, null));

    ledger.append(List.of(first, second));
    ledger.append(List.of(first));

    assertThat(ledger.all()).containsExactlyInAnyOrder(first, first, second);
    assertThat(data.resolve("refine/classes/a.jsonl")).exists();
  }

  @Test
  @Tag("scenario:refine/a-red-check-keeps-its-head-commit")
  void readsAnEntryKeptBeforeCommitsWereCarriedAsBlank() throws IOException {
    Files.createDirectories(data.resolve("refine/classes"));
    Files.writeString(
        data.resolve("refine/classes/a.jsonl"),
        """
        {"key":"a","kind":"other","at":1,"task":"ABC-1","source":"stops","subject":"s"}
        """);

    assertThat(new ClassLedger(new JsonMapper(), new Layout(data, null)).all())
        .containsExactly(first);
  }

  @Test
  void readsNothingBeforeAnythingIsKept() {
    assertThat(new ClassLedger(new JsonMapper(), new Layout(data, null)).all()).isEmpty();
  }

  @Test
  void failsWhereClassFileIsNotJson() throws IOException {
    Files.createDirectories(data.resolve("refine/classes"));
    Files.writeString(data.resolve("refine/classes/a.jsonl"), "not json\n");
    ClassLedger ledger = new ClassLedger(new JsonMapper(), new Layout(data, null));

    assertThatThrownBy(ledger::all).isInstanceOf(ClassLedgerFailed.class);
  }

  @Test
  void appendFailsWhereClassFileCannotBeWritten() throws IOException {
    Files.createDirectories(data.resolve("refine/classes/a.jsonl"));
    ClassLedger ledger = new ClassLedger(new JsonMapper(), new Layout(data, null));

    assertThatThrownBy(() -> ledger.append(List.of(first))).isInstanceOf(ClassLedgerFailed.class);
  }

  @Test
  void recordFailsWhereEventFileCannotBeWritten() throws IOException {
    Files.createDirectories(data.resolve("refine/events/a.jsonl"));
    ClassLedger ledger = new ClassLedger(new JsonMapper(), new Layout(data, null));
    ClassEvent event = new ClassEvent("a", ClassEvent.Kind.ACCEPTED, 3, "https://host.invalid/r/1");

    assertThatThrownBy(() -> ledger.record(event)).isInstanceOf(ClassLedgerFailed.class);
  }

  @Test
  void readsTheEventsKeptUnderEveryClass() throws IOException {
    Files.createDirectories(data.resolve("refine/events"));
    Files.writeString(
        data.resolve("refine/events/a.jsonl"),
        """
        {"key":"a","kind":"PROPOSED","at":1,"detail":"https://host.invalid/r/1"}
        {"key":"a","kind":"REJECTED","at":2,"detail":"too broad"}
        """);
    ClassLedger ledger = new ClassLedger(new JsonMapper(), new Layout(data, null));

    assertThat(ledger.events())
        .containsExactly(
            new ClassEvent("a", ClassEvent.Kind.PROPOSED, 1, "https://host.invalid/r/1"),
            new ClassEvent("a", ClassEvent.Kind.REJECTED, 2, "too broad"));
  }

  @Test
  void keepsTheReasonOfAnEventAndReadsItBack() {
    ClassLedger ledger = new ClassLedger(new JsonMapper(), new Layout(data, null));
    ClassEvent event =
        new ClassEvent("a", ClassEvent.Kind.REJECTED, 3, "https://host.invalid/r/1", "too broad");

    ledger.record(event);

    assertThat(ledger.events()).containsExactly(event);
  }

  @Test
  void keepsAnEventUnderItsClassAndReadsItBack() {
    ClassLedger ledger = new ClassLedger(new JsonMapper(), new Layout(data, null));
    ClassEvent event = new ClassEvent("a", ClassEvent.Kind.ACCEPTED, 3, "https://host.invalid/r/1");

    ledger.record(event);

    assertThat(ledger.events()).containsExactly(event);
    assertThat(data.resolve("refine/events/a.jsonl")).exists();
  }
}
