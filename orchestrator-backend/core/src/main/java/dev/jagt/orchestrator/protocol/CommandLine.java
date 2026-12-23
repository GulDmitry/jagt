package dev.jagt.orchestrator.protocol;

import java.util.List;

/**
 * A shell line read once: one simple command, several joined by an operator, or a line whose
 * meaning only a shell could say.
 */
public sealed interface CommandLine {

  static CommandLine parse(String line) {
    return new CommandLineReader(line).read();
  }

  /** One command: a program and its words, quotes removed. */
  record Simple(List<String> words) implements CommandLine {}

  /** Simple commands joined by {@code ;}, {@code &}, {@code &&}, {@code ||} or a pipe. */
  record Compound(List<Simple> commands) implements CommandLine {}

  /** A line holding an unquoted redirect, substitution, expansion, newline or an open quote. */
  record Opaque(String cause) implements CommandLine {}
}
