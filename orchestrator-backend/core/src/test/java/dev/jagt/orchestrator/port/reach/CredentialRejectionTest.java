package dev.jagt.orchestrator.port.reach;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CredentialRejectionTest {

  @ParameterizedTest
  @ValueSource(
      strings = {
        "HTTP 401: Unauthorized",
        "error: 403 Forbidden",
        "Your token has expired",
        "The token has been revoked",
        "Bad credentials",
        "gh: HTTP 403",
        "request failed with status code 401",
        "{\"status\": 403, \"message\": \"denied\"}",
        "The requested URL returned error: 401",
        "To get started with GitHub CLI, please run: gh auth login"
      })
  void aReadWhoseSentenceSaysTheCredentialWasRejectedIsRejected(String said) {
    assertThat(CredentialRejection.in(said)).isTrue();
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "HTTP 403: API rate limit exceeded",
        "dial tcp: no such host",
        "exited 1: merge conflict in file",
        "exited 1: issue 403 asks for port 14013 on ABC-401",
        "exited 1: expected 200 but the body said 403 sites",
        ""
      })
  void aReadFailingForAnyOtherCauseIsNotRejected(String said) {
    assertThat(CredentialRejection.in(said)).isFalse();
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "Could not resolve com.example:lib. Received status code 401 from server: Unauthorized",
        "npm error 403 Forbidden - GET https://registry.example.invalid/pkg",
        "FAILURE\nCould not GET resource 'https://registry.example.invalid/a'. 403 Forbidden"
      })
  void aBuildLogLineFetchingFromTheRegistryAndSayingItRefusedIsRejected(String log) {
    assertThat(CredentialRejection.inBuildLog(log)).isTrue();
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "PaymentTest: expected 200 but was 403",
        "Could not resolve com.example:lib\nbut a 403 Forbidden line elsewhere",
        "npm error code E500\nHTTP 401 in a test"
      })
  void aBuildLogWhoseRejectionSignAndFetchSignSitOnDifferentLinesIsNotRejected(String log) {
    assertThat(CredentialRejection.inBuildLog(log)).isFalse();
  }
}
