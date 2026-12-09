package dev.jagt.orchestrator.task.repo;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class ReposTest {

  private final TaskRepo api = TaskRepo.of("api", "/api");

  private final TaskRepo web =
      TaskRepo.of("web", "/web").withMrUrl("http://host/web/-/merge_requests/1");

  @Test
  void leadsWithTheFirstRepositoryHoldingRequest() {
    Repos repos = new Repos(List.of(api, web));

    assertThat(repos.holderFirst()).containsExactly(web, api);
  }

  @Test
  void keepsTheOrderWhereNoRepositoryHoldsRequest() {
    Repos repos = new Repos(List.of(api, TaskRepo.of("web", "/web")));

    assertThat(repos.holderFirst()).containsExactly(api, TaskRepo.of("web", "/web"));
  }

  @Test
  void keepsTheOrderWhereThePrimaryHoldsTheRequest() {
    Repos repos = new Repos(List.of(web, api));

    assertThat(repos.holderFirst()).containsExactly(web, api);
  }
}
