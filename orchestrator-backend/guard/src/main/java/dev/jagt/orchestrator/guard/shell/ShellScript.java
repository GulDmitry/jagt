package dev.jagt.orchestrator.guard.shell;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * A shell text read for a guard: every simple command in order, a here-document body and a quoted
 * string being data, and the text a {@code sh -c} or {@code eval} runs read in place. It refuses
 * nothing: what a shell could only say at run time stays a word such as {@code $name}.
 */
public final class ShellScript {

  private static final int NESTING = 5;

  private ShellScript() {}

  public static List<Statement> read(String text) {
    return read(text, 0);
  }

  private static List<Statement> read(String text, int depth) {
    List<Statement> flat = new ArrayList<>();
    for (Statement statement : new ScriptReader(text).read()) {
      Optional<String> inner =
          Invocation.of(statement)
              .nestedText()
              .filter(nested -> depth < NESTING && !nested.isEmpty());
      if (inner.isPresent()) {
        flat.addAll(read(inner.get(), depth + 1));
      } else {
        flat.add(statement);
      }
    }
    return flat;
  }
}
