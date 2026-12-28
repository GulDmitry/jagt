package dev.jagt.orchestrator.surface.board.auth;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.port.channel.UserNotifier;
import dev.jagt.orchestrator.service.log.BoardUrl;
import dev.jagt.orchestrator.service.session.SessionStreams;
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
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockReset;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@MockitoBean(
    types = {UserNotifier.class, SessionStreams.class},
    reset = MockReset.NONE)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest(
    classes = PasswordLoginBoardTest.Board.class,
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
      "orchestrator.auth.mode=password",
      "orchestrator.auth.backoff.failures=2",
      "server.forward-headers-strategy=native",
      "orchestrator.auth.passwordHash=$2y$04$.W6F.lVT3xhLTvtg8hW1WuEf2QP.enJ4zNrFWqlXmuBhzZndQnIiu"
    })
@interface PasswordLoginBoardTest {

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
  class Board {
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
    FakeClock clock() {
      return new FakeClock();
    }
  }
}
