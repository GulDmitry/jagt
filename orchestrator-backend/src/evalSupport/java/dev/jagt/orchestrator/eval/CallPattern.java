package dev.jagt.orchestrator.eval;

import java.util.regex.Pattern;

/** A name that matches whole and an argument that matches anywhere, both regular expressions. */
public record CallPattern(String name, String argument) {

  boolean matches(HeardCall call) {
    return Pattern.matches(name, call.name())
        && Pattern.compile(argument).matcher(call.argument()).find();
  }

  String describe() {
    return name + " " + argument;
  }
}
