package dev.jagt.orchestrator.service.gate;

import dev.jagt.orchestrator.port.assistant.ReadVerbs;
import dev.jagt.orchestrator.port.assistant.ReadVerbs.Verb;
import dev.jagt.orchestrator.protocol.CommandLine;
import dev.jagt.orchestrator.protocol.CommandLine.Compound;
import dev.jagt.orchestrator.protocol.CommandLine.Opaque;
import dev.jagt.orchestrator.protocol.CommandLine.Simple;
import dev.jagt.orchestrator.service.gate.ReadScopes.ReadScope;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

/**
 * The one command a headless read may run: a parsed simple command whose program, subcommand and
 * options {@link ReadVerbs} names, every value and path inside the round's worktrees.
 */
final class ReadLine {

  private static final String GIT = "git";
  private static final String DIRECTORY = "-C";
  private static final List<String> NO_PROGRAMS = List.of("--no-ext-diff", "--no-textconv");
  private static final Pattern COUNT = Pattern.compile("-\\d+");

  /** A format naming a signature runs the configured gpg. */
  private static final String SIGNATURE = "%G";

  private ReadLine() {}

  static Optional<String> refusal(ReadScope read, String command, Path here) {
    CommandLine parsed = CommandLine.parse(command);
    return shapeRefusal(parsed, command)
        .or(() -> wordsRefusal(read, ((Simple) parsed).words(), here));
  }

  private static Optional<String> shapeRefusal(CommandLine parsed, String command) {
    if (parsed instanceof Opaque opaque) {
      return Optional.of(
          "jagt refuses this command in a read: one plain command, no redirect, substitution,"
              + " expansion or open quote ("
              + opaque.cause()
              + "). For a revision write a SHA, A..B, A...B, --skip=N -n 1.");
    }
    if (parsed instanceof Compound) {
      return Optional.of("jagt refuses this command in a read: one command, never several joined.");
    }
    if (command.contains(SIGNATURE)) {
      return Optional.of("jagt refuses %G in a read: a signature format runs the configured gpg.");
    }
    return Optional.empty();
  }

  private static Optional<String> wordsRefusal(ReadScope read, List<String> words, Path here) {
    String program = words.getFirst();
    if (!ReadVerbs.programs().contains(program)) {
      return Optional.of(
          "jagt refuses " + program + " in a read: only " + ReadVerbs.programs() + " run.");
    }
    boolean elsewhere = GIT.equals(program) && words.size() > 3 && DIRECTORY.equals(words.get(1));
    if (elsewhere && !ReadPaths.isRoot(read, here, words.get(2))) {
      return Optional.of(
          "jagt refuses git -C on anything but one of the round's worktrees: a repository"
              + " the diff committed would run its own config.");
    }
    return verbRefusal(read, words, here, elsewhere);
  }

  private static Optional<String> verbRefusal(
      ReadScope read, List<String> words, Path here, boolean elsewhere) {
    String program = words.getFirst();
    int at = elsewhere ? 3 : 1;
    boolean subcommanded = ReadVerbs.takesSubcommand(program);
    String subcommand = subcommanded && at < words.size() ? words.get(at) : ReadVerbs.NONE;
    Optional<Verb> verb = ReadVerbs.verb(program, subcommand);
    if (verb.isEmpty()) {
      return Optional.of(
          "jagt refuses "
              + program
              + " "
              + subcommand
              + " in a read: only "
              + ReadVerbs.subcommands(program)
              + " run.");
    }
    List<String> arguments = words.subList(subcommanded ? at + 1 : at, words.size());
    Path repository = elsewhere ? here.resolve(words.get(2)) : here;
    return programRefusal(program, subcommand, verb.get(), arguments)
        .or(() -> argumentRefusal(read, repository, program, verb.get(), arguments));
  }

  private static Optional<String> programRefusal(
      String program, String subcommand, Verb verb, List<String> arguments) {
    if (verb.runsProgram() && !arguments.containsAll(NO_PROGRAMS)) {
      return Optional.of(
          "jagt refuses "
              + program
              + " "
              + subcommand
              + " in a read without --no-ext-diff --no-textconv:"
              + " a repository's config would run a program.");
    }
    return Optional.empty();
  }

  private static Optional<String> argumentRefusal(
      ReadScope read, Path repository, String program, Verb verb, List<String> arguments) {
    boolean paths = false;
    for (String argument : arguments) {
      paths |= "--".equals(argument);
      boolean positional = paths || !argument.startsWith("-");
      String value = positional ? argument : valueOf(argument, verb);
      if (value == null) {
        return Optional.of(
            "jagt refuses "
                + program
                + " "
                + argument
                + " in a read: only "
                + verb.options().stream().sorted().collect(Collectors.joining(" "))
                + " are allowed.");
      }
      if (!insideEveryPathOf(read, repository, value, positional && !GIT.equals(program))) {
        return Optional.of(
            "jagt refuses the path " + argument + ": a read stays inside the round's worktrees.");
      }
    }
    return Optional.empty();
  }

  /**
   * What an allowed option carries, empty when it carries nothing, or null when the option is not
   * allowed.
   */
  private static @Nullable String valueOf(String argument, Verb verb) {
    String name = argument.split("=", 2)[0];
    if (verb.options().contains(name)) {
      return argument.length() > name.length() ? argument.substring(name.length() + 1) : "";
    }
    if (verb.takesCount() && COUNT.matcher(argument).matches()) {
      return "";
    }
    return argument.length() > 2 && !argument.startsWith("--") ? bundleValue(argument, verb) : null;
  }

  /**
   * A bundle of short flags such as {@code -rn} is each flag alone; a flag that takes a value ends
   * the bundle and carries the rest. Null when one flag is not in the row.
   */
  private static @Nullable String bundleValue(String bundle, Verb verb) {
    for (int at = 1; at < bundle.length(); at++) {
      String flag = "-" + bundle.charAt(at);
      if (!verb.options().contains(flag)) {
        return null;
      }
      if (verb.valuedShort().contains(flag)) {
        return bundle.substring(at + 1);
      }
    }
    return "";
  }

  private static boolean insideEveryPathOf(
      ReadScope read, Path repository, String value, boolean wholeWord) {
    if (wholeWord) {
      return ReadPaths.inside(read, repository, value);
    }
    return Stream.of(value.split("[=:,]"))
        .filter(piece -> piece.startsWith("/") || ReadPaths.PARENT.matcher(piece).find())
        .allMatch(piece -> ReadPaths.inside(read, repository, piece));
  }
}
