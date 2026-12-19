package technical.maintainability.modularity;

import dev.jagt.orchestrator.SourceRoots;
import java.nio.file.Path;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.stream.Stream;

final class CommitLiterals {

  private static final Pattern LITERAL =
      Pattern.compile("\"\"\"(.*?)\"\"\"|\"((?:[^\"\\\\\\n]|\\\\.)*)\"", Pattern.DOTALL);
  private static final Pattern HASH =
      Pattern.compile("(?<![0-9A-Za-z])[0-9a-f]{7,40}(?![0-9A-Za-z])");

  private CommitLiterals() {}

  static Stream<Hit> in(Path file) {
    return LITERAL
        .matcher(SourceRoots.read(file))
        .results()
        .flatMap(literal ->
            HASH.matcher(Objects.requireNonNullElse(literal.group(1), literal.group(2))).results())
        .map(hash -> new Hit(file, hash.group()));
  }

  record Hit(Path file, String hash) {}
}
