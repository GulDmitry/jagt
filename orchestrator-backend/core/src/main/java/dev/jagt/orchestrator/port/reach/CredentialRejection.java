package dev.jagt.orchestrator.port.reach;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Whether a failed read's own sentence says the seam rejected the credential presented: a word of
 * refusal, or 401 or 403 only where a client names it as a status.
 */
public final class CredentialRejection {

  private static final List<String> SIGNS =
      List.of(
          "unauthorized",
          "unauthorised",
          "forbidden",
          "bad credentials",
          "invalid token",
          "token is invalid",
          "token expired",
          "expired token",
          "token has expired",
          "token has been revoked",
          "revoked",
          "not logged in",
          "auth login");
  private static final Pattern STATUS =
      Pattern.compile("(?:http|status(?: code)?|error|response|returned)[\\s:=\"']*\\(?40[13]\\b");
  private static final List<String> FETCH_SIGNS =
      List.of(
          "could not resolve",
          "could not get resource",
          "failed to fetch",
          "get http",
          "received status code");
  private static final String RATE_LIMITED = "rate limit";

  private CredentialRejection() {}

  public static boolean in(String said) {
    String lower = said.toLowerCase(Locale.ROOT);
    return !lower.contains(RATE_LIMITED)
        && (STATUS.matcher(lower).find() || SIGNS.stream().anyMatch(lower::contains));
  }

  /** A build log's rejection is a line that both fetches from a registry and says it refused. */
  public static boolean inBuildLog(String log) {
    return log.lines()
        .anyMatch(line -> {
          String lower = line.toLowerCase(Locale.ROOT);
          return FETCH_SIGNS.stream().anyMatch(lower::contains) && in(line);
        });
  }
}
