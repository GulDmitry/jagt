package dev.jagt.orchestrator.guard.write;

import dev.jagt.orchestrator.guard.shell.Invocation;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/** The programs that write the files their operands or an output option name. */
final class FileWrites {

  private static final String OUTPUT = "--output";
  private static final String DD_TARGET = "of=";
  private static final Pattern CURL_OUTPUT_FLAG = Pattern.compile("-[a-zA-Z]*[oO]");

  private FileWrites() {}

  static Optional<List<String>> everyOperand(Invocation invocation) {
    return Optional.of(invocation.operands());
  }

  static Optional<List<String>> lastOperand(Invocation invocation) {
    List<String> operands = invocation.operands();
    return Optional.of(operands.isEmpty() ? List.of() : List.of(operands.getLast()));
  }

  static Optional<List<String>> noFileNamed(Invocation invocation) {
    return Optional.of(List.of());
  }

  static Optional<List<String>> dd(Invocation invocation) {
    return Optional.of(
        invocation.args().stream()
            .filter(arg -> arg.startsWith(DD_TARGET))
            .map(arg -> arg.substring(DD_TARGET.length()))
            .toList());
  }

  static Optional<List<String>> curl(Invocation invocation) {
    List<String> args = invocation.args();
    return IntStream.range(0, args.size())
        .filter(i -> isOutputOption(args.get(i)))
        .boxed()
        .findFirst()
        .map(option -> fileAfter(args, option));
  }

  private static boolean isOutputOption(String arg) {
    return CURL_OUTPUT_FLAG.matcher(arg).matches()
        || OUTPUT.equals(arg)
        || "--remote-name".equals(arg);
  }

  private static List<String> fileAfter(List<String> args, int option) {
    String arg = args.get(option);
    boolean named = arg.endsWith("o") || OUTPUT.equals(arg);
    return named && option + 1 < args.size() ? List.of(args.get(option + 1)) : List.of();
  }
}
