package dev.jagt.orchestrator.adapter.agent;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Properties;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.core.io.ClassPathResource;

/**
 * The words one CLI's own resource declares for its sessions beside the events: what a compaction,
 * a usage limit, a trust dialog and a first-run prompt are called there.
 */
public final class SessionTexts {

  static final String COMPACTED_START = "compacted-start";
  static final String RATE_LIMIT_ERROR = "rate-limit-error";
  static final String CONTINUING_END = "continuing-end";
  static final String TRUST_DIALOG = "trust-dialog";
  static final String FIRST_RUN_PROMPT = "first-run-prompt";

  private SessionTexts() {}

  /** The error word that means a usage limit, or blank where this CLI says nothing. */
  public static String rateLimitError(String runtime) {
    return declared(runtime).getProperty(RATE_LIMIT_ERROR, "");
  }

  /** The reasons a session ends that a new start follows at once, or none. */
  public static Set<String> continuingEnds(String runtime) {
    return Arrays.stream(declared(runtime).getProperty(CONTINUING_END, "").split(","))
        .map(String::strip)
        .filter(reason -> !reason.isEmpty())
        .collect(Collectors.toUnmodifiableSet());
  }

  /**
   * Phrases only this CLI's trust dialog shows, any one meaning a session waits on it; none where
   * undeclared.
   */
  public static Set<String> trustDialog(String runtime) {
    return phrases(runtime, TRUST_DIALOG);
  }

  /** Phrases only this CLI's first-run onboarding shows; none where undeclared. */
  public static Set<String> firstRunPrompt(String runtime) {
    return phrases(runtime, FIRST_RUN_PROMPT);
  }

  private static Set<String> phrases(String runtime, String key) {
    return Arrays.stream(declared(runtime).getProperty(key, "").split("\\|"))
        .map(String::strip)
        .filter(phrase -> !phrase.isEmpty())
        .collect(Collectors.toUnmodifiableSet());
  }

  /**
   * What this CLI calls a start that follows a compaction, or blank where it says nothing about
   * starts.
   */
  public static String compactedStart(String runtime) {
    return declared(runtime).getProperty(COMPACTED_START, "");
  }

  public static Properties declared(String runtime) {
    Properties declared = new Properties();
    try (InputStream in =
        new ClassPathResource("hooks/" + runtime + ".properties").getInputStream()) {
      declared.load(in);
    } catch (IOException _) {
      return new Properties();
    }
    return declared;
  }
}
