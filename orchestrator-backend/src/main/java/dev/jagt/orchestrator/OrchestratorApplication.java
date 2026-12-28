package dev.jagt.orchestrator;

import dev.jagt.orchestrator.adapter.host.SystemHost;
import dev.jagt.orchestrator.adapter.instance.InstanceCommand;
import dev.jagt.orchestrator.config.home.ShippedFiles;
import dev.jagt.orchestrator.config.path.InstanceHome;
import dev.jagt.orchestrator.config.path.OrchestratorRoot;
import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.port.host.layout.Instance;
import dev.jagt.orchestrator.surface.ui.Console;
import dev.jagt.orchestrator.surface.ui.FailurePage;
import dev.jagt.orchestrator.surface.ui.log.LogFileRoll;
import dev.jagt.orchestrator.surface.ui.log.LogTarget;
import dev.jagt.orchestrator.surface.ui.log.PortCheck;
import java.time.ZoneOffset;
import java.util.Locale;
import java.util.Optional;
import java.util.TimeZone;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class OrchestratorApplication {

  public static void main(String[] args) {
    Locale.setDefault(Locale.ENGLISH);
    TimeZone.setDefault(TimeZone.getTimeZone(ZoneOffset.UTC));
    HostMachine host = new SystemHost();
    if (args.length > 0 && "instance".equals(args[0])) {
      System.exit(
          new InstanceCommand(host, RuntimeWiring.utcClock(), System.out, System.err)
              .run(java.util.List.of(args).subList(1, args.length)));
    }
    Console console = new Console(System.out, System.err);
    Optional<String> refused = InstanceHome.refusal(args, host);
    if (refused.isPresent()) {
      console.say("start refused: " + refused.get());
      System.exit(1);
      return;
    }
    OrchestratorRoot.installedRootOutside(args, host)
        .ifPresent(
            home -> ShippedFiles.placeInto(home, Thread.currentThread().getContextClassLoader()));
    new StartRetry(given -> application(console).run(given), FailurePage::listen, host, console)
        .run(withConfigFile(args, host));
  }

  /**
   * A launch is the only place that knows where `jagt.yml` is before a context exists. Not the
   * packaged {@code application.yml}: an import written there is loaded by every test context too.
   */
  static String[] withConfigFile(String[] args, HostMachine host) {
    String resolved = OrchestratorRoot.configFileOutside(args, host).toString();
    Instance instance = InstanceHome.named(args, host);
    // Pinned as well as imported: `root` inside that file would otherwise send the bean to a second
    // jagt.yml.
    // Spring joins a repeated argument with a comma, so the human's own is replaced, not repeated.
    return java.util.stream.Stream.concat(
            java.util.Arrays.stream(args)
                .filter(arg -> !arg.startsWith("--orchestrator.config-file="))
                .filter(arg -> !arg.startsWith("--orchestrator.instance=")),
            java.util.stream.Stream.of(
                "--spring.config.additional-location=optional:file:" + resolved,
                "--orchestrator.config-file=" + resolved,
                "--orchestrator.instance=" + instance.name(),
                "--orchestrator.default-socket=" + (instance.isLive() ? "" : instance.socket()),
                "--orchestrator.default-data=" + OrchestratorRoot.dataOutside(args, host)))
        .toArray(String[]::new);
  }

  // Visible for a test: the REGISTRATION is what breaks while the listener itself works.
  static SpringApplication application(Console console) {
    SpringApplication application = new SpringApplication(OrchestratorApplication.class);
    application.addListeners(
        new PortCheck(System::exit, console),
        new LogTarget(),
        new LogFileRoll(RuntimeWiring.utcClock(), System.err));
    return application;
  }
}
