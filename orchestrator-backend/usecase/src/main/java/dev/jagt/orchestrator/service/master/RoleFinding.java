package dev.jagt.orchestrator.service.master;

import dev.jagt.orchestrator.port.assistant.RoundReviewer.Finding;
import dev.jagt.orchestrator.service.OneLine;
import java.util.Locale;
import java.util.stream.Stream;

/** A finding as the round's reader named it, with the role that made it. */
public record RoleFinding(String role, Finding finding) {

  /** Opens a finding asking the session for evidence. */
  static final String SHOW = "show: ";

  public FindingIdentity identity() {
    return new FindingIdentity(
        normal(finding.file()), normal(finding.anchor()), normal(finding.kind()));
  }

  /** A request for evidence decides nothing, so no later round is bound by it. */
  public boolean settles() {
    return !finding.is(Finding.Severity.UNPROVEN);
  }

  /** Names the file, anchor and kind, so a later reader can name the same finding the same way. */
  public String line() {
    String where = (OneLine.of(finding.file()) + " " + OneLine.of(finding.anchor())).strip();
    String named =
        String.join(
            ", ",
            Stream.of(finding.pattern(), finding.kind())
                .map(OneLine::of)
                .filter(part -> part != null && !part.isEmpty())
                .toList());
    return "- ["
        + role
        + "] "
        + (where.isEmpty() ? "" : where + " — ")
        + (settles() ? "" : SHOW)
        + OneLine.of(finding.issue())
        + (named.isEmpty() ? "" : " (" + named + ")");
  }

  private static String normal(String part) {
    return part.strip().toLowerCase(Locale.ROOT);
  }
}
