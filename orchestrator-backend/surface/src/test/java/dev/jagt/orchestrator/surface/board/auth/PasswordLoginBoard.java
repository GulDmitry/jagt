package dev.jagt.orchestrator.surface.board.auth;

import dev.jagt.orchestrator.config.OrchestratorPaths;
import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.service.log.BoardUrl;
import dev.jagt.orchestrator.surface.board.auth.attempts.LoginAttempts;
import dev.jagt.orchestrator.surface.board.auth.attempts.LoginAudit;
import dev.jagt.orchestrator.surface.board.auth.attempts.LoginBackoff;
import dev.jagt.orchestrator.surface.board.auth.attempts.PasswordLoginOutcome;
import dev.jagt.orchestrator.surface.board.files.BoardFolder;
import dev.jagt.orchestrator.surface.board.files.BoardProperties;
import dev.jagt.orchestrator.surface.board.filter.Doors;
import dev.jagt.orchestrator.surface.board.terminal.SessionSocket;
import dev.jagt.orchestrator.surface.board.terminal.SessionSocketRoute;
import dev.jagt.orchestrator.surface.mcp.refusal.RootToken;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeHost;
import java.time.Clock;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

@SpringBootConfiguration
@EnableAutoConfiguration
@EnableConfigurationProperties({AuthProperties.class, LoginBackoff.class})
@Import({
  PasswordLogin.class,
  Doors.class,
  LoginAttempts.class,
  LoginAudit.class,
  PasswordLoginOutcome.class,
  SessionSocket.class,
  SessionSocketRoute.class
})
class PasswordLoginBoard {
  @Bean
  BoardCsp boardCsp() {
    return new BoardCsp(
        new BoardFolder(
            new BoardProperties(null),
            new OrchestratorPaths(OrchestratorProperties.defaults(), FakeHost.machine())));
  }

  @Bean
  RootToken rootToken() {
    return _ -> false;
  }

  @Bean
  BoardUrl boardUrl() {
    return new BoardUrl("8290", "");
  }

  @Bean
  Clock clock() {
    return new FakeClock();
  }
}
