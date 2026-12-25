package dev.jagt.orchestrator.guard.write;

import dev.jagt.orchestrator.guard.shell.Invocation;
import dev.jagt.orchestrator.guard.shell.ShellScript;
import dev.jagt.orchestrator.guard.shell.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * The writes a shell text makes, read from its parsed statements: a redirect, {@code tee}, {@code
 * cp} or {@code mv}, {@code sed -i}, {@code perl -i}, {@code dd}, {@code curl -o}, a Python {@code
 * open(..., 'w')}, and the verbs that change a tree or a repository. A path held in a variable the
 * text assigned is read through.
 */
public final class ShellWrites {

  private static final Pattern VARIABLE = Pattern.compile("\\$(\\w+|\\{\\w+\\})");
  private static final String EXPORT = "export";
  private static final String CD = "cd";
  private static final Map<String, Function<Invocation, Optional<List<String>>>> READERS =
      Map.ofEntries(
          family("tee", FileWrites::everyOperand),
          family("cp", FileWrites::lastOperand),
          family("mv", FileWrites::lastOperand),
          family("rm", FileWrites::noFileNamed),
          family("touch", FileWrites::noFileNamed),
          family("mkdir", FileWrites::noFileNamed),
          family("ln", FileWrites::noFileNamed),
          family("chmod", FileWrites::noFileNamed),
          family("sed", new InPlaceEdit("", "-f")::targets),
          family("perl", new InPlaceEdit("MmIeEx", "-E")::targets),
          family("dd", FileWrites::dd),
          family("curl", FileWrites::curl),
          family("git", GitWrites::read));
  private static final Pattern PYTHON = Pattern.compile("python[0-9.]*");

  private final Map<String, String> variables = new HashMap<>();
  private final List<Write> writes = new ArrayList<>();
  private String directory = "";

  private ShellWrites() {}

  public static List<Write> of(String text) {
    ShellWrites reader = new ShellWrites();
    for (Statement statement : ShellScript.read(text)) {
      reader.add(statement);
    }
    return reader.writes;
  }

  private static Map.Entry<String, Function<Invocation, Optional<List<String>>>> family(
      String program, Function<Invocation, Optional<List<String>>> reader) {
    return Map.entry(program, reader);
  }

  private void add(Statement statement) {
    for (String target : statement.redirects()) {
      if (!"/dev/null".equals(target)) {
        writes.add(new Write("redirect", placed(expand(target))));
      }
    }
    Invocation invocation = Invocation.of(statement);
    if (invocation.isAssignmentOnly()) {
      assign(statement.words());
      return;
    }
    if (EXPORT.equals(invocation.program())) {
      assign(invocation.args());
    }
    if (CD.equals(invocation.program())) {
      enter(invocation.operands());
    }
    reader(invocation.program())
        .apply(invocation)
        .ifPresent(targets -> record(invocation.program(), targets));
  }

  private static Function<Invocation, Optional<List<String>>> reader(String program) {
    if (PYTHON.matcher(program).matches()) {
      return PythonWrites::candidates;
    }
    return READERS.getOrDefault(program, ShellWrites::nothing);
  }

  private static Optional<List<String>> nothing(Invocation invocation) {
    return Optional.empty();
  }

  private void record(String by, List<String> targets) {
    if (targets.isEmpty()) {
      writes.add(new Write(by, null));
    }
    targets.forEach(target -> writes.add(new Write(by, placed(expand(target)))));
  }

  private void enter(List<String> operands) {
    String folder = operands.isEmpty() ? "" : expand(operands.getFirst());
    directory = folder.isEmpty() || folder.contains("$") ? "" : placed(folder);
  }

  private String placed(String target) {
    boolean anchored = target.startsWith("/") || target.startsWith("~");
    return directory.isEmpty() || anchored ? target : directory + "/" + target;
  }

  private void assign(List<String> words) {
    for (String word : words) {
      int equals = word.indexOf('=');
      if (equals > 0) {
        variables.put(word.substring(0, equals), expand(word.substring(equals + 1)));
      }
    }
  }

  private String expand(String word) {
    Matcher matcher = VARIABLE.matcher(word);
    return matcher.replaceAll(found -> {
      String name = found.group(1).replaceAll("[{}]", "");
      return Matcher.quoteReplacement(variables.getOrDefault(name, found.group()));
    });
  }

  /** One write: what writes and the file it writes, when the text names it. */
  public record Write(String by, @Nullable String target) {}
}
