package dev.jagt.orchestrator.port.assistant;

import dev.jagt.orchestrator.task.launch.RoutingAnswer;
import dev.jagt.orchestrator.task.launch.RoutingQuestion;
import dev.jagt.orchestrator.task.launch.RulePair;
import java.util.List;

/**
 * Which repository a work item belongs in, and what the written routing rules say. Every call is
 * booked. Each call is given the prompt to ask, built by the caller.
 */
public interface RoutingAssistant {

  /**
   * The answer is one of the question's project keys or {@code "none"}; anything else is a read
   * that failed in the shape of an answer.
   */
  Answer<RoutingAnswer> routeProject(RoutingQuestion question, String prompt);

  /**
   * Which of {@code rules} the placing of {@code ticketKey} has just contradicted — asked only
   * where a human placed by hand what a written rule had placed elsewhere. One of those rules, or
   * {@code "none"}, which is the usual answer.
   */
  Answer<String> staleRule(String ticketKey, List<String> rules, String prompt);

  /** Two of {@code rules} that place the same items in other words, or {@code "none"} for both. */
  Answer<RulePair> sameRules(List<String> rules, String prompt);
}
