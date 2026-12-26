package dev.jagt.orchestrator.adapter.codehost;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.port.codehost.OpenThreads;
import dev.jagt.orchestrator.port.codehost.RequestDraft;
import dev.jagt.orchestrator.task.observe.Reading;
import java.util.List;
import org.junit.jupiter.api.Test;

abstract class ChosenCodeHostContractTest {

  static final String PROJECT = "shop";
  static final String REMOTE = "https://git.example.invalid/shop/web.git";
  static final String OPEN_BRANCH = "feature/open";
  static final String OPEN_URL = "https://git.example.invalid/shop/web/pull/5";
  static final String FREE_BRANCH = "feature/free";
  static final String UNKNOWN_URL = "https://git.example.invalid/shop/web/pull/99";

  private static final RequestDraft OPEN_DRAFT =
      new RequestDraft(OPEN_BRANCH, "main", "Add a thing", "It adds a thing.");
  private static final RequestDraft FREE_DRAFT =
      new RequestDraft(FREE_BRANCH, "main", "Add a thing", "It adds a thing.");

  abstract CodeHost host();

  @Test
  void openRequestOfAnswersTheAddressOfTheRequestOpenFromTheBranch() {
    assertThat(host().openRequestOf(PROJECT, REMOTE, OPEN_BRANCH))
        .isEqualTo(new Reading.Read<>(OPEN_URL));
  }

  @Test
  void openRequestOfAnswersNothingForTheBranchWithNoOpenRequest() {
    assertThat(host().openRequestOf(PROJECT, REMOTE, FREE_BRANCH))
        .isEqualTo(new Reading.Read<>(""));
  }

  @Test
  void openRequestOpensNoSecondRequestFromTheBranchThatHasOne() {
    assertThat(host().openRequest(PROJECT, REMOTE, OPEN_DRAFT).facts()).contains(OPEN_URL);
  }

  @Test
  void openRequestAnswersTheAddressOfTheNewRequestFromTheBranchWithNone() {
    Answer<String> opened = host().openRequest(PROJECT, REMOTE, FREE_DRAFT);

    assertThat(opened.facts()).hasValueSatisfying(url -> assertThat(url).contains("/pull/"));
  }

  @Test
  void openThreadsOfTheRequestWithNoThreadsHoldNoneAwaitingAnAnswer() {
    assertThat(host().openThreads(PROJECT, OPEN_URL))
        .isInstanceOfSatisfying(
            Reading.Read.class,
            read ->
                assertThat(read.value())
                    .isInstanceOfSatisfying(
                        OpenThreads.class,
                        threads -> {
                          assertThat(threads.total()).isZero();
                          assertThat(threads.newestNotes()).isEmpty();
                        }));
  }

  @Test
  void resolvedNotesOfTheRequestWithNoResolvedThreadAreEmpty() {
    assertThat(host().resolvedNotes(PROJECT, OPEN_URL)).isEqualTo(new Reading.Read<>(List.of()));
  }

  @Test
  void closeRequestAnswersWhereTheRequestIsOpen() {
    assertThat(host().closeRequest(PROJECT, REMOTE, OPEN_URL).facts()).isPresent();
  }

  @Test
  void closeRequestFailsWhereNoRequestIsOpenAtTheAddress() {
    Answer<String> closed = host().closeRequest(PROJECT, REMOTE, UNKNOWN_URL);

    assertThat(closed.facts()).isEmpty();
    assertThat(closed.failure()).isNotBlank();
  }
}
