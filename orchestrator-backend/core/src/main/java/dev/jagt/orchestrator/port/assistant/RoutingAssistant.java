package dev.jagt.orchestrator.port.assistant;

import dev.jagt.orchestrator.task.launch.RoutingAnswer;
import dev.jagt.orchestrator.task.launch.RoutingQuestion;
import dev.jagt.orchestrator.task.launch.RulePair;
import java.util.List;

/**
 * Which repository a work item belongs in, what the written routing rules say, and the one read of
 * a human's own scheduled job. Every call is booked. Each call is given the prompt to ask, built by
 * the caller.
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

  /**
   * One tick of a human's own job: {@code prompt} asked with only {@code tools} allowed, each by
   * its CLI name or a bare server for its reads; {@code label} names the job in the books.
   */
  Answer<JobReport> ownJob(String label, String prompt, List<String> tools);

  /** {@code notifies} true asks the human to read {@code summary} now. */
  record JobReport(String summary, boolean notifies) {}
}
