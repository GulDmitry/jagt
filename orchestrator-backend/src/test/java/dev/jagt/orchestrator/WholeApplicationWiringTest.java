package dev.jagt.orchestrator;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.command.GlobalCommands;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.service.assistant.TicketReader;
import dev.jagt.orchestrator.surface.mcp.McpController;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;

class WholeApplicationWiringTest extends WholeApplication {

  private final GlobalCommands globals;

  @Autowired
  WholeApplicationWiringTest(ApplicationContext context, GlobalCommands globals) {
    super(context);
    this.globals = globals;
  }

  @Test
  void theApplicationStartsWithEveryBeanWiredSoStartupBreakFailsHereAndNotOnLaunch() {
    assertThat(context().getBean(McpController.class)).isNotNull();
    assertThat(context().getBean(GlobalCommands.class)).isNotNull();
    assertThat(context().getBean(TicketReader.class)).isNotNull();
  }

  @Test
  void readsTheMacKeychainAndSkipsTheLinuxSandboxCheckOnMacos() {
    assertThat(context().containsBean("claudeKeychain")).isTrue();
    assertThat(context().containsBean("claudeSandboxCheck")).isFalse();
  }

  @Test
  void keepsTheDevelopersOwnStateFileOutOfBootedContext() {
    assertThat(context().getBean(OrchestratorPaths.class).layout().stateFile().toString())
        .startsWith(root().toString());
  }

  @Test
  void everyCommandIsRunnableByTheMasterOrSaysWhyItIsNot() {
    assertThat(globals.all())
        .allSatisfy(command ->
            assertThat(command.whyNotTheArbiter().map(String::isBlank).orElse(false))
                .as(command.id())
                .isFalse());
  }
}
