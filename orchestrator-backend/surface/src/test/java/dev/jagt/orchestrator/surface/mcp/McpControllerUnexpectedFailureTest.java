package dev.jagt.orchestrator.surface.mcp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.surface.mcp.refusal.MasterToken;
import dev.jagt.orchestrator.surface.mcp.refusal.McpFailures;
import dev.jagt.orchestrator.testing.FakeClock;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.json.JsonMapper;

class McpControllerUnexpectedFailureTest {

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "{\"jsonrpc\":\"2.0\",\"id\":7,\"method\":\"ping\"}|200|"
            + "\"id\":7,\"error\":{\"code\":-32603,\"message\":\"state is broken\"}",
        "{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}|204|''"
      })
  void answersInternalErrorToRequestsAndNothingToNotificationsWhenAnUnexpectedFailureEscapes(
      String request, int status, String reply) throws Exception {
    JsonMapper mapper = new JsonMapper();
    StateService state = mock(StateService.class);
    when(state.findByWorktree(any())).thenThrow(new NullPointerException("state is broken"));
    MasterToken root = mock(MasterToken.class);
    when(root.presentedBy(any())).thenReturn(true);
    McpProtocolService protocol =
        new McpProtocolService(
            mapper,
            TestBuildPropertiesBuilder.buildProperties().build(),
            state,
            new FakeClock(),
            List.of());
    MockMvc mvc =
        MockMvcBuilders.standaloneSetup(new McpController(protocol, state, mapper, root))
            .setControllerAdvice(new McpFailures(mapper))
            .build();

    MvcResult result =
        mvc.perform(
                post("/mcp")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-Working-Directory", "/nowhere")
                    .content(request))
            .andReturn();

    assertThat(result.getResponse().getStatus()).isEqualTo(status);
    assertThat(result.getResponse().getContentAsString())
        .contains(reply)
        .doesNotContain("NullPointerException")
        .doesNotContain(" at ");
  }
}
