package dev.jagt.orchestrator.adapter.agent;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;

/**
 * Which of one CLI's own events mean what to jagt, as a resource per runtime: this is vendor
 * knowledge, and it changes when the CLI does. A runtime with no resource of its own maps nothing.
 */
public final class SessionHooks {

  /**
   * Declarations that are not an event-to-state line: one is answered, the other is a vendor's
   * word.
   */
  private static final String GATE = "gate";

  private static final String PERMISSION_EVENT = "permission-request";
  private static final String TURN_END = "turn-end";
  private static final String PROMPT_GATE = "prompt-gate";
  private static final String TURN_FAILURE = "turn-failure";
  private static final Set<String> NOT_A_STATE =
      Set.of(
          GATE,
          PROMPT_GATE,
          SessionTexts.COMPACTED_START,
          PERMISSION_EVENT,
          TURN_END,
          TURN_FAILURE,
          SessionTexts.RATE_LIMIT_ERROR,
          SessionTexts.CONTINUING_END,
          SessionTexts.TRUST_DIALOG,
          SessionTexts.FIRST_RUN_PROMPT);

  private SessionHooks() {}

  /** The event this CLI answers with allow or deny, or nothing where it has none. */
  public static Optional<String> gate(String runtime) {
    return Optional.ofNullable(SessionTexts.declared(runtime).getProperty(GATE));
  }

  /**
   * The event ending every turn, answered with whether the turn may end, or nothing where it has
   * none.
   */
  public static Optional<String> turnEnd(String runtime) {
    return Optional.ofNullable(SessionTexts.declared(runtime).getProperty(TURN_END));
  }

  /**
   * The event firing as a human submits a prompt, answered with whether it may reach the model;
   * none where absent.
   */
  public static Optional<String> promptGate(String runtime) {
    return Optional.ofNullable(SessionTexts.declared(runtime).getProperty(PROMPT_GATE));
  }

  /** The event ending a turn on an API error, or nothing where this CLI has none. */
  public static Optional<String> turnFailure(String runtime) {
    return Optional.ofNullable(SessionTexts.declared(runtime).getProperty(TURN_FAILURE));
  }

  /** The event firing as a permission prompt opens, or nothing where this CLI has none. */
  public static Optional<String> permissionRequest(String runtime) {
    return Optional.ofNullable(SessionTexts.declared(runtime).getProperty(PERMISSION_EVENT));
  }

  /**
   * Event to state, in a fixed order so the generated file does not churn between provisionings.
   */
  public static Map<String, String> of(String runtime) {
    Properties declared = SessionTexts.declared(runtime);
    Map<String, String> events = new LinkedHashMap<>();
    new TreeSet<>(declared.stringPropertyNames())
        .stream()
            .filter(event -> !NOT_A_STATE.contains(event))
            .forEach(event -> events.put(event, declared.getProperty(event)));
    return events;
  }
}
