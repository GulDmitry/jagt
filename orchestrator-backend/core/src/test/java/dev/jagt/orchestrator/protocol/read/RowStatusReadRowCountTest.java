package dev.jagt.orchestrator.protocol.read;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.acceptance.AcceptanceVerdict;
import dev.jagt.orchestrator.task.acceptance.AcceptanceVerdict.Row;
import dev.jagt.orchestrator.task.acceptance.AcceptanceVerdict.Status;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class RowStatusReadRowCountTest {

  @Test
  @Tag("scenario:acceptance/fewer-rows-than-criteria")
  void refusesAnswerWithFewerRowsThanTheTicketHasCriteria() {
    AcceptanceVerdict one =
        new AcceptanceVerdict(
            "abc@1",
            "",
            List.of(new Row("it greets", Status.MET, "")),
            "",
            "",
            AcceptanceVerdict.Flows.none());

    assertThat(RowStatusRead.violations(one, 3))
        .singleElement()
        .satisfies(violation -> assertThat(violation.expected()).contains("3"));
  }

  @Test
  void acceptsAnswerWithOneRowPerCriterion() {
    AcceptanceVerdict two =
        new AcceptanceVerdict(
            "abc@1",
            "",
            List.of(new Row("it greets", Status.MET, ""), new Row("it leaves", Status.NOT_MET, "")),
            "",
            "",
            AcceptanceVerdict.Flows.none());

    assertThat(RowStatusRead.violations(two, 2)).isEmpty();
  }

  @Test
  void acceptsAnyRowCountWhereTheTicketCountsNoCriteria() {
    AcceptanceVerdict one =
        new AcceptanceVerdict(
            "abc@1",
            "",
            List.of(new Row("it greets", Status.MET, "")),
            "",
            "",
            AcceptanceVerdict.Flows.none());

    assertThat(RowStatusRead.violations(one, 0)).isEmpty();
  }

  @ParameterizedTest
  @Tag("scenario:acceptance/fewer-rows-than-criteria")
  @ValueSource(strings = {"Criteria 1-32", "criteria 1–32", "Criteria 3 to 9", "AC 2..5"})
  void refusesRowNamingRangeOfCriteria(String criterion) {
    AcceptanceVerdict range =
        new AcceptanceVerdict(
            "abc@1",
            "",
            List.of(new Row(criterion, Status.UNPROVABLE, "")),
            "",
            "",
            AcceptanceVerdict.Flows.none());

    assertThat(RowStatusRead.violations(range, 0))
        .singleElement()
        .satisfies(violation -> assertThat(violation.field()).contains(criterion));
  }

  @Test
  void acceptsRowWhoseOwnCriterionTextHoldsRange() {
    AcceptanceVerdict row =
        new AcceptanceVerdict(
            "abc@1",
            "",
            List.of(new Row("Rows 1-25 show on the first page", Status.MET, "")),
            "",
            "",
            AcceptanceVerdict.Flows.none());

    assertThat(RowStatusRead.violations(row, 1)).isEmpty();
  }

  @Test
  void closesAnswerStillMalformedAsFailedNamingTheCause() {
    AcceptanceVerdict range =
        new AcceptanceVerdict(
            "abc@1",
            "",
            List.of(new Row("Criteria 1-32", Status.UNPROVABLE, "")),
            "",
            "",
            AcceptanceVerdict.Flows.none());

    assertThat(RowStatusRead.closed(range, 32).failure()).contains("Criteria 1-32");
  }
}
