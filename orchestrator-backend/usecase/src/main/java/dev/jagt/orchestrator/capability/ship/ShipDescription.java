package dev.jagt.orchestrator.capability.ship;

import java.util.List;

/** The instruction for a request's description: a template's sections, then the verdict line. */
final class ShipDescription {

  static final String NO_VERDICT = "none";

  private ShipDescription() {}

  /** Empty where the template names no section. */
  static String of(List<String> template, String verdict) {
    if (template.isEmpty()) {
      return "";
    }
    return "The request's description holds, in this order, one heading per section with the text"
        + " you reported under it: "
        + String.join(", ", template)
        + ". Its last line is exactly \"Review verdict: "
        + verdict
        + "\".\n";
  }
}
