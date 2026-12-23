package dev.jagt.orchestrator.protocol;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.protocol.CommandLine.Simple;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.constraints.IntRange;

class CommandLineProperties {

  private static final String ALLOWED = "git log --no-ext-diff --no-textconv -n 1 HEAD";
  private static final String OPERATORS = ";&|<>$`()*?[]{}~^\\\n";

  @Property
  void metacharacterRefused(
      @ForAll @IntRange(min = 0, max = 45) int at, @ForAll @IntRange(min = 0, max = 18) int which) {
    String line = ALLOWED.substring(0, at) + OPERATORS.charAt(which) + ALLOWED.substring(at);

    assertThat(CommandLine.parse(line)).isNotInstanceOf(Simple.class);
  }
}
