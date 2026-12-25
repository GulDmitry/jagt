package dev.jagt.orchestrator.guard.write;

import dev.jagt.orchestrator.guard.shell.Invocation;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/** An editor that rewrites its files in place: {@code sed -i}, {@code perl -pi}. */
final class InPlaceEdit {

  private static final Pattern SHORT_OPTIONS = Pattern.compile("-[a-zA-Z]+");
  private static final Pattern LONG_FORM = Pattern.compile("-[^-].*");

  private final String otherSwitches;
  private final String scriptOption;

  InPlaceEdit(String otherSwitches, String scriptOption) {
    this.otherSwitches = otherSwitches;
    this.scriptOption = scriptOption;
  }

  Optional<List<String>> targets(Invocation invocation) {
    return inPlace(invocation) ? Optional.of(editedFiles(invocation.args())) : Optional.empty();
  }

  private boolean inPlace(Invocation invocation) {
    return invocation.args().stream()
        .anyMatch(arg ->
            arg.startsWith("--in-place")
                || (LONG_FORM.matcher(arg).matches()
                    && !otherSwitches.contains(arg.substring(1, 2))
                    && arg.contains("i")));
  }

  private List<String> editedFiles(List<String> args) {
    List<String> files = new ArrayList<>();
    boolean scriptGiven = false;
    int at = 0;
    while (at < args.size()) {
      String arg = args.get(at);
      boolean option = arg.startsWith("-");
      boolean script = option && takesScript(arg);
      scriptGiven |= script;
      if (!option && !arg.isEmpty()) {
        files.add(arg);
      }
      at += script ? 2 : 1;
    }
    return scriptGiven || files.isEmpty() ? files : files.subList(1, files.size());
  }

  private boolean takesScript(String arg) {
    return scriptOption.equals(arg) || (SHORT_OPTIONS.matcher(arg).matches() && arg.endsWith("e"));
  }
}
