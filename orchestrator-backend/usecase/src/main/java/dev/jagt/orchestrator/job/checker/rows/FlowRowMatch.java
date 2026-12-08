package dev.jagt.orchestrator.job.checker.rows;

import dev.jagt.orchestrator.task.acceptance.AcceptanceVerdict.Row;
import java.util.List;
import java.util.regex.Pattern;

final class FlowRowMatch {

  private FlowRowMatch() {}

  static int indexOf(List<Row> rows, String criterion) {
    if (criterion.isBlank()) {
      return -1;
    }
    for (int index = 0; index < rows.size(); index++) {
      if (names(rows.get(index).criterion(), criterion)) {
        return index;
      }
    }
    return -1;
  }

  private static boolean names(String rowCriterion, String flowCriterion) {
    return !rowCriterion.isBlank()
        && (mentions(rowCriterion, flowCriterion) || mentions(flowCriterion, rowCriterion));
  }

  private static boolean mentions(String text, String token) {
    return Pattern.compile("(?i)(^|\\W)" + Pattern.quote(token.strip()) + "(\\W|$)")
        .matcher(text)
        .find();
  }
}
