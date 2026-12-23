package dev.jagt.orchestrator.adapter.assistant;

import java.util.List;
import java.util.function.IntSupplier;

/**
 * What one call sent and received, in characters: {@code toolResults} is asked once the call has
 * returned.
 */
record CallSizes(int prompt, int prefix, IntSupplier toolResults) {

  static CallSizes of(List<String> cmd, IntSupplier toolResults) {
    int flag = cmd.indexOf("-p");
    int appended = cmd.indexOf("--append-system-prompt");
    int prompt = flag > 0 ? cmd.get(flag - 1).length() : 0;
    int prefix = appended >= 0 && appended + 1 < cmd.size() ? cmd.get(appended + 1).length() : 0;
    return new CallSizes(prompt + prefix, prefix, toolResults);
  }
}
