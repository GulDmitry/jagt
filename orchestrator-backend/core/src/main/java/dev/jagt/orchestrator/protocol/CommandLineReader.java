package dev.jagt.orchestrator.protocol;

import dev.jagt.orchestrator.protocol.CommandLine.Compound;
import dev.jagt.orchestrator.protocol.CommandLine.Opaque;
import dev.jagt.orchestrator.protocol.CommandLine.Simple;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;

final class CommandLineReader {

  private static final String EXPANDING = "$`\\<>()*?[]{}~^";
  private static final String EMPTY = "empty command";

  private final String line;
  private final List<Simple> commands = new ArrayList<>();
  private final List<String> words = new ArrayList<>();
  private String word = "";
  private boolean started;
  private int at;

  CommandLineReader(String line) {
    this.line = line;
  }

  CommandLine read() {
    while (at < line.length()) {
      String refused = step(next());
      if (refused != null) {
        return new Opaque(refused);
      }
    }
    endWord();
    if (!endCommand()) {
      return new Opaque(EMPTY);
    }
    return commands.size() == 1 ? commands.getFirst() : new Compound(List.copyOf(commands));
  }

  private char next() {
    char c = line.charAt(at);
    at++;
    return c;
  }

  private @Nullable String step(char c) {
    if (c == '\'' || c == '"') {
      return quoted(c);
    }
    if (c == ';' || c == '&' || c == '|') {
      return operator(c);
    }
    if (c == ' ' || c == '\t') {
      endWord();
      return null;
    }
    String refused = refusal(c);
    if (refused == null) {
      word = word.concat(String.valueOf(c));
      started = true;
    }
    return refused;
  }

  private @Nullable String refusal(char c) {
    if (c == '\n' || c == '\r') {
      return "newline";
    }
    if (EXPANDING.indexOf(c) >= 0 || (!started && (c == '#' || c == '='))) {
      return "unquoted " + c;
    }
    return null;
  }

  private @Nullable String operator(char c) {
    endWord();
    if (c != ';' && at < line.length() && line.charAt(at) == c) {
      at++;
    }
    return endCommand() ? null : EMPTY;
  }

  private @Nullable String quoted(char quote) {
    started = true;
    while (at < line.length()) {
      char c = next();
      if (c == quote) {
        return null;
      }
      if (quote == '"' && (c == '$' || c == '`' || c == '\\')) {
        return "expansion in double quotes";
      }
      word = word.concat(String.valueOf(c));
    }
    return "open quote";
  }

  private void endWord() {
    if (started) {
      words.add(word);
      word = "";
      started = false;
    }
  }

  private boolean endCommand() {
    if (words.isEmpty()) {
      return false;
    }
    commands.add(new Simple(List.copyOf(words)));
    words.clear();
    return true;
  }
}
