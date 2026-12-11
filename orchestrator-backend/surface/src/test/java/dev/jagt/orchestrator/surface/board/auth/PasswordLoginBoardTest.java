package dev.jagt.orchestrator.surface.board.auth;

import dev.jagt.orchestrator.port.channel.UserNotifier;
import dev.jagt.orchestrator.service.session.SessionStreams;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@MockitoBean(types = {UserNotifier.class, SessionStreams.class})
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest(
    classes = PasswordLoginBoard.class,
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
      "orchestrator.auth.mode=password",
      "orchestrator.auth.backoff.failures=2",
      "server.forward-headers-strategy=native",
      "orchestrator.auth.passwordHash=$2y$04$.W6F.lVT3xhLTvtg8hW1WuEf2QP.enJ4zNrFWqlXmuBhzZndQnIiu"
    })
@interface PasswordLoginBoardTest {}
