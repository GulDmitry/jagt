package dev.jagt.orchestrator.guard.write;

import dev.jagt.orchestrator.guard.shell.Invocation;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/** A Python source, its {@code -c} text or its heredoc, that opens a file for writing. */
final class PythonWrites {

  private static final Pattern LITERAL = Pattern.compile("[\"']([^\"'\\n]+)[\"']");
  private static final Pattern WRITE =
      Pattern.compile("open\\([^)]*,\\s*[\"'][wax]|write_text|write_bytes");

  private PythonWrites() {}

  /** Every string literal of a source that writes: the file it names is one of them. */
  static Optional<List<String>> literals(Invocation invocation) {
    List<String> args = invocation.args();
    int code = args.indexOf("-c");
    String source = code >= 0 && code + 1 < args.size() ? args.get(code + 1) : invocation.heredoc();
    if (!WRITE.matcher(source).find()) {
      return Optional.empty();
    }
    return Optional.of(LITERAL.matcher(source).results().map(found -> found.group(1)).toList());
  }
}
