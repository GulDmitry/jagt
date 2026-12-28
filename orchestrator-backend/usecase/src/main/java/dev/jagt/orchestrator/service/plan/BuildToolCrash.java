package dev.jagt.orchestrator.service.plan;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The build tool's own exception in a failed run's output, where no test failed. */
public final class BuildToolCrash {

  private static final Pattern EXCEPTION =
      Pattern.compile(
          "(?m)^\\W*((?:java\\.nio\\.file\\.NoSuchFileException|java\\.io\\.UncheckedIOException"
              + "|java\\.io\\.IOException).*)$");
  private static final Pattern FAILED_TEST =
      Pattern.compile("(?m)^.+ > .+ FAILED$|There were failing tests|tests completed");

  private BuildToolCrash() {}

  /** The exception's line; EMPTY where the output names none or names a failed test too. */
  public static Optional<String> error(String output) {
    Matcher exception = EXCEPTION.matcher(output);
    return exception.find() && !FAILED_TEST.matcher(output).find()
        ? Optional.of(exception.group(1).strip())
        : Optional.empty();
  }

  public static boolean in(String output) {
    return error(output).isPresent();
  }
}
