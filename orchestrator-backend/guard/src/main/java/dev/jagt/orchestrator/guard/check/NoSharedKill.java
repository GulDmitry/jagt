package dev.jagt.orchestrator.guard.check;

import dev.jagt.orchestrator.guard.shell.Invocation;
import dev.jagt.orchestrator.guard.shell.ShellScript;
import dev.jagt.orchestrator.guard.shell.Statement;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Refuses a Bash call that stops every Gradle daemon, kills java or gradle by name, stops or
 * removes every container, or signals the session itself or a pid variable it was told to protect.
 */
public final class NoSharedKill implements CommandCheck {

  private static final Set<String> GRADLE = Set.of("gradlew", "gradle", "gradlew.bat");
  private static final Set<String> KILLERS = Set.of("kill", "pkill", "killall");
  private static final Set<String> CONTAINER_WRITES = Set.of("kill", "stop", "rm", "pause");
  private static final Pattern SHARED_NAME = Pattern.compile("gradle|java|GradleDaemon");
  private static final String SHARED =
      """
      Refused: this stops every Gradle daemon or java process on the machine, other runs \
      included. Stop only your own run: kill the pid of its gradlew client; the daemon then \
      cancels that build alone.\
      """;
  private static final String CONTAINERS =
      """
      Refused: this stops or removes every container on the machine, other runs included. Name \
      your own containers, or select them with docker ps --filter.\
      """;

  private final List<String> protectedNames;
  private final Pattern protectedVariable;

  public NoSharedKill(List<String> variables) {
    protectedNames = Stream.concat(Stream.of("PPID"), variables.stream()).toList();
    protectedVariable =
        Pattern.compile(
            "(^|[^A-Za-z_])\\$\\{?(" + String.join("|", protectedNames) + ")([^A-Za-z0-9_]|$)");
  }

  @Override
  public Verdict judge(String input) {
    List<Statement> script = ShellScript.read(input);
    for (int i = 0; i < script.size(); i++) {
      Invocation invocation = Invocation.of(script.get(i));
      if (stopsContainers(script, i)) {
        return Verdict.refuse(CONTAINERS);
      }
      Verdict verdict = killVerdict(invocation);
      if (verdict instanceof Verdict.Refused) {
        return verdict;
      }
    }
    return Verdict.pass();
  }

  private Verdict killVerdict(Invocation invocation) {
    String program = invocation.program();
    if (GRADLE.contains(program) && invocation.args().contains("--stop")) {
      return Verdict.refuse(SHARED);
    }
    if (!KILLERS.contains(program)) {
      return Verdict.pass();
    }
    if (!"kill".equals(program) && invocation.args().stream().anyMatch(this::namesSharedProcess)) {
      return Verdict.refuse(SHARED);
    }
    if (invocation.args().stream().anyMatch(arg -> protectedVariable.matcher(arg).find())) {
      return Verdict.refuse(
          "Refused: this signals the session that runs it ("
              + String.join("|", protectedNames)
              + "). Stop only a process you started: kill <numeric pid>.");
    }
    return Verdict.pass();
  }

  private boolean namesSharedProcess(String arg) {
    return SHARED_NAME.matcher(arg).find();
  }

  private static boolean stopsContainers(List<Statement> script, int at) {
    Docker docker = Docker.of(Invocation.of(script.get(at)));
    if (docker.prunes()) {
      return true;
    }
    Docker next =
        at + 1 < script.size() ? Docker.of(Invocation.of(script.get(at + 1))) : Docker.NONE;
    boolean piped = at + 1 < script.size() && script.get(at + 1).link() == Statement.Link.PIPE;
    boolean substituted =
        at + 1 < script.size() && script.get(at + 1).link() == Statement.Link.SUBSTITUTION;
    if (docker.listsEverything() && piped) {
      return "xargs".equals(Invocation.of(script.get(at + 1)).program())
          && Docker.afterXargs(Invocation.of(script.get(at + 1))).writes();
    }
    return docker.writes() && substituted && next.listsEverything();
  }

  /** The words of a docker call that name its command, never its options. */
  private record Docker(List<String> command, List<String> args) {

    static final Docker NONE = new Docker(List.of(), List.of());

    static Docker of(Invocation invocation) {
      return "docker".equals(invocation.program()) ? fromArgs(invocation.args()) : NONE;
    }

    static Docker afterXargs(Invocation xargs) {
      int docker = xargs.args().indexOf("docker");
      return docker < 0 ? NONE : fromArgs(xargs.args().subList(docker + 1, xargs.args().size()));
    }

    private static Docker fromArgs(List<String> args) {
      List<String> command = args.stream().filter(arg -> !arg.startsWith("-")).limit(2).toList();
      return new Docker(command, args);
    }

    private String verb() {
      boolean grouped = command.size() > 1 && "container".equals(command.getFirst());
      return grouped ? command.get(1) : command.isEmpty() ? "" : command.getFirst();
    }

    boolean prunes() {
      boolean group =
          !command.isEmpty() && Set.of("system", "container").contains(command.getFirst());
      return group && command.size() > 1 && "prune".equals(command.get(1));
    }

    boolean listsEverything() {
      boolean lists = Set.of("ps", "ls").contains(verb());
      return lists && args.stream().noneMatch(arg -> arg.startsWith("--filter"));
    }

    boolean writes() {
      return CONTAINER_WRITES.contains(verb());
    }
  }
}
