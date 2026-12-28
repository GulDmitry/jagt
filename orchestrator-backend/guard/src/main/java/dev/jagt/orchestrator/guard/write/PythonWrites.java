package dev.jagt.orchestrator.guard.write;

import dev.jagt.orchestrator.guard.shell.Invocation;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/** A Python source, its {@code -c} text or its heredoc, that writes a file. */
final class PythonWrites {

  private static final String QUOTED = "[\"']([^\"'\\n]+)[\"']";
  private static final String MODE = "[\"'](?:[wax][bt+]*|r[bt]*\\+[bt]*)[\"']";
  private static final Pattern LITERAL = Pattern.compile(QUOTED);
  private static final Pattern WRITE =
      Pattern.compile(
          "open\\((?:[^()]|\\([^()]*\\))*,\\s*(?:mode\\s*=\\s*)?"
              + MODE
              + "|\\.open\\(\\s*"
              + MODE
              + "|write_text|write_bytes|shutil\\.(?:copy2?|copyfile|copytree|move)"
              + "|os\\.(?:rename|replace)|\\.rename\\(|inplace\\s*=\\s*True"
              + "|O_WRONLY|O_RDWR|O_CREAT");
  private static final Pattern JOINED = Pattern.compile("(?:join|Path)\\(([^()]*)\\)");
  private static final Pattern CHAINED =
      Pattern.compile(QUOTED + "(?:\\)?\\s*/\\s*" + QUOTED + ")+");

  private PythonWrites() {}

  /**
   * Every path the source of a writing call may name: a string literal, a literal run joined by
   * {@code join}, {@code Path} or {@code /}, an operand the call hands the source.
   */
  static Optional<List<String>> candidates(Invocation invocation) {
    List<String> args = invocation.args();
    int code = args.indexOf("-c");
    boolean inline = code >= 0 && code + 1 < args.size();
    String source = inline ? args.get(code + 1) : invocation.heredoc();
    if (!WRITE.matcher(source).find()) {
      return Optional.empty();
    }
    List<String> found = new ArrayList<>(literals(source));
    JOINED.matcher(source).results().forEach(joined -> found.add(joinedLiterals(joined)));
    CHAINED.matcher(source).results().forEach(chain -> found.add(joinedLiterals(chain)));
    found.addAll(args);
    return Optional.of(found);
  }

  private static List<String> literals(String text) {
    return LITERAL.matcher(text).results().map(literal -> literal.group(1)).toList();
  }

  private static String joinedLiterals(MatchResult run) {
    return String.join("/", literals(run.group()));
  }
}
