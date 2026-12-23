package dev.jagt.orchestrator.protocol.plan;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * What the session of one part is briefed with: its item, its own detail section and the detail
 * sections of the parts it waits for.
 */
public final class PartBrief {

  private static final String HEADING = "## Parts";
  private static final String DETAIL_HEADING = "### ";

  private PartBrief() {}

  /** Empty where the plan names no such part. */
  public static String of(String plan, String id) {
    Optional<PlanParts.Part> own =
        PlanParts.partsIn(plan).stream().filter(part -> part.id().equals(id)).findFirst();
    if (own.isEmpty()) {
      return "";
    }
    Map<String, String> details = detailsIn(plan);
    Stream<String> contracts =
        own.get().after().stream()
            .filter(earlier -> !details.getOrDefault(earlier, "").isEmpty())
            .map(earlier -> "Contract from " + earlier + ":\n" + details.get(earlier));
    Stream<String> head =
        Stream.of(
            "Part " + id + " (" + own.get().repo() + "): " + own.get().slice(),
            "Report every status of this part with part=" + id + ".",
            details.getOrDefault(id, ""));
    return Stream.concat(head, contracts)
        .filter(block -> !block.isEmpty())
        .collect(Collectors.joining("\n"));
  }

  private static Map<String, String> detailsIn(String plan) {
    Map<String, String> details = new LinkedHashMap<>();
    String current = "";
    StringBuilder body = new StringBuilder();
    for (String line : PlanSection.under(HEADING, plan).lines()) {
      if (line.startsWith(DETAIL_HEADING)) {
        details.merge(current, body.toString().strip(), (held, more) -> held + "\n" + more);
        current = line.substring(DETAIL_HEADING.length()).strip();
        body.setLength(0);
      } else {
        body.append(line).append('\n');
      }
    }
    details.merge(current, body.toString().strip(), (held, more) -> held + "\n" + more);
    return details;
  }
}
