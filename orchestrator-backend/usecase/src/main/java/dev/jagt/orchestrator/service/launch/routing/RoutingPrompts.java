package dev.jagt.orchestrator.service.launch.routing;

import static dev.jagt.orchestrator.service.assistant.prompt.ReadRules.FAILURE;

import dev.jagt.orchestrator.protocol.ProjectRead;
import dev.jagt.orchestrator.protocol.RuleRead;
import dev.jagt.orchestrator.task.launch.RoutingQuestion;
import dev.jagt.orchestrator.task.ticket.TicketFacts;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** The words each routing read is asked in. */
public final class RoutingPrompts {

  private RoutingPrompts() {}

  public static String route(RoutingQuestion question) {
    TicketFacts item = question.item();
    return "<role>You place one work item in the repository whose code has to change.</role>\n"
        + "<task>The item is \""
        + item.key()
        + " — "
        + item.title()
        + "\". OPEN it with the matching tracker MCP tool and read it: its description, its"
        + " components, its epic, whatever says which system changes. Its board says nothing"
        + " about which repository that is.</task>\n"
        + "<rules>The repositories configured here, each with what it is:\n"
        + listed(question.projects())
        + "\n"
        + written(question.rules())
        + precedents(question.precedents())
        + "Answer project with the ONE key whose repository the work belongs in, or "
        + ProjectRead.NONE
        + " where the item does not say clearly enough to be sure — a wrong repository costs"
        + " more than a human being asked. reason is one line.\n"
        + "Answer rule with the short phrase that would place the NEXT item like this one, and"
        + " ONLY where placing this one took something no label carried — leave it EMPTY"
        + " otherwise, an obvious placement being worth nothing to write down. Where a rule"
        + " above already covers this case, answer ITS phrase character for character rather"
        + " than a rewording: two wordings of one rule are two rules, and this file is read"
        + " whole every time."
        + FAILURE
        + "</rules>\n"
        + "<examples>\n"
        + "Repositories shop (the storefront) and ledger (invoicing); item \"ABC-42 — Invoice"
        + " PDF shows the wrong VAT\", its description saying the VAT sum is computed by the"
        + " invoicing service: project=ledger, reason=\"the VAT sum is computed there\".\n"
        + "Same repositories; item \"ABC-43 — Make it faster\" with no description: project="
        + ProjectRead.NONE
        + ", reason=\"the item names no system\".\n"
        + "</examples>\n"
        + "Respond directly, no preamble.";
  }

  public static String staleRule(String ticketKey, String project, List<String> rules) {
    return "<role>You find the written rule a person has just contradicted.</role>\n"
        + "<task>A person placed the work item "
        + ticketKey
        + " in the repository '"
        + project
        + "' by hand. Read that item with the matching tracker MCP tool.</task>\n"
        + "<rules>These rules are written down here:\n"
        + String.join("\n", rules)
        + "\n"
        + "Answer rule with the ONE of them that would have sent this item somewhere else, or "
        + RuleRead.NONE
        + " where none of them covers it — which is the usual answer, and retiring a"
        + " rule that was never wrong costs more than leaving it. reason is one line."
        + FAILURE
        + "</rules>\n"
        + "Respond directly, no preamble.";
  }

  public static String sameRules(List<String> rules) {
    return "<role>You find two written routing rules that say the same thing.</role>\n"
        + "<rules>These rules place work items in repositories:\n"
        + String.join("\n", rules)
        + "\n"
        + "Answer kept and duplicate with two of them that would place the same items in the"
        + " same repository, worded differently. kept is the clearer wording. Answer "
        + RuleRead.NONE
        + " for both where no two do, which is the usual answer."
        + FAILURE
        + "</rules>\n"
        + "Respond directly, no preamble.";
  }

  private static String listed(Map<String, String> projects) {
    return projects.entrySet().stream()
        .map(entry -> "- " + entry.getKey() + ": " + entry.getValue())
        .collect(Collectors.joining("\n"));
  }

  /** What the install wrote down itself, which outranks a pattern because a human meant it. */
  private static String written(List<String> rules) {
    return rules.isEmpty()
        ? ""
        : "Rules this install has written, which outrank everything above:\n"
            + String.join("\n", rules)
            + "\n";
  }

  /**
   * Where items like this one were actually worked on, which is the only evidence here nobody wrote
   * down.
   */
  private static String precedents(List<String> precedents) {
    return precedents.isEmpty()
        ? ""
        : "Items finished before, and the repository each was done in:\n"
            + String.join("\n", precedents)
            + "\n";
  }
}
