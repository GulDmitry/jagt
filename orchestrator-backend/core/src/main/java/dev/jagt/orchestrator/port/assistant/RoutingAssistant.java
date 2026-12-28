package dev.jagt.orchestrator.port.assistant;

import dev.jagt.orchestrator.port.channel.ModelSettings;
import dev.jagt.orchestrator.task.launch.RoutingAnswer;
import dev.jagt.orchestrator.task.launch.RoutingQuestion;
import dev.jagt.orchestrator.task.launch.RulePair;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Which repository a work item belongs in, what the written routing rules say, the one read of a
 * human's own scheduled job and the refine role's one change as text. Every call is booked. Each
 * call is given the prompt to ask, built by the caller.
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

  /**
   * One delivery a model channel makes: {@code prompt} asked with {@code input}, the servers of
   * {@code settings} allowed in full, the answer held to the channel's schema.
   */
  Answer<ChannelReport> deliver(String label, String prompt, String input, ModelSettings settings);

  /**
   * The change {@code prompt} asks for, written as files by their path in the repository and the
   * one test that proves it; the model reads nothing and writes nothing but its answer.
   */
  Answer<ChangeDraft> proposeChange(String label, String prompt);

  /**
   * {@code rootCause} in a sentence; {@code test} names the one test class that proves {@code
   * files}.
   */
  record ChangeDraft(String rootCause, String test, Map<String, String> files) {}

  /** What a model said of one delivery; {@code evidence} is what it saw land. */
  record ChannelReport(Outcome outcome, boolean retry, String reason, String evidence) {

    public enum Outcome {
      DELIVERED,
      SKIPPED,
      FAILED;

      @Override
      public String toString() {
        return name().toLowerCase(Locale.ROOT);
      }
    }
  }

  /** {@code notifies} true asks the human to read {@code summary} now. */
  record JobReport(String summary, boolean notifies) {}
}
