package dev.jagt.orchestrator.service.repo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.git.RepositoryReads;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class RequestProjectTest {

  private final ConfigService config = mock(ConfigService.class);
  private final RepositoryReads repositoryReads = mock(RepositoryReads.class);
  private final RequestProject projects = new RequestProject(config, repositoryReads);

  @Test
  void namesTheProjectWhoseOriginTheRequestUrlBelongsTo() {
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    new LinkedHashMap<>(
                        Map.of(
                            "api", new ProjectConfig("/srv/api", "origin/main", "dev", List.of()),
                            "web",
                                new ProjectConfig("/srv/web", "origin/main", "dev", List.of())))));
    when(repositoryReads.remoteUrl(Path.of("/srv/api"))).thenReturn("git@host.test:group/api.git");
    when(repositoryReads.remoteUrl(Path.of("/srv/web"))).thenReturn("git@host.test:group/web.git");

    assertThat(projects.of("https://host.test/group/web/-/merge_requests/4")).isEqualTo("web");
  }

  @Test
  void doesNotGiveRequestToTheProjectWhosePathIsOnlyPrefixOfItsRepository() {
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    new TreeMap<>(
                        Map.of(
                            "api", new ProjectConfig("/srv/api", "origin/main", "dev", List.of()),
                            "shop",
                                new ProjectConfig("/srv/shop", "origin/main", "dev", List.of())))));
    when(repositoryReads.remoteUrl(Path.of("/srv/api"))).thenReturn("git@host.test:group/api.git");
    when(repositoryReads.remoteUrl(Path.of("/srv/shop")))
        .thenReturn("git@host.test:group/api-shop.git");

    assertThat(projects.of("https://host.test/group/api-shop/-/merge_requests/4"))
        .isEqualTo("shop");
  }

  @Test
  void skipsProjectWithNoRemoteWhenNamingTheOwnerOfRequest() {
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    new TreeMap<>(
                        Map.of(
                            "local", new ProjectConfig("/srv/local", "main", "dev", List.of()),
                            "web",
                                new ProjectConfig("/srv/web", "origin/main", "dev", List.of())))));
    when(repositoryReads.remoteUrl(Path.of("/srv/local")))
        .thenThrow(new IllegalStateException("no such remote"));
    when(repositoryReads.remoteUrl(Path.of("/srv/web"))).thenReturn("git@host.test:group/web.git");

    assertThat(projects.of("https://host.test/group/web/-/merge_requests/4")).isEqualTo("web");
  }

  @Test
  void refusesRequestUrlNoConfiguredProjectOwns() {
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of("api", new ProjectConfig("/srv/api", "origin/main", "dev", List.of()))));
    when(repositoryReads.remoteUrl(Path.of("/srv/api"))).thenReturn("git@host.test:group/api.git");

    assertThatThrownBy(() -> projects.of("https://host.test/group/web/-/merge_requests/4"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage(
            "no configured project matches request url:"
                + " https://host.test/group/web/-/merge_requests/4");
  }

  @Test
  void refusalNamesTheProjectWhoseRemoteCouldNotBeRead() {
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of("api", new ProjectConfig("/srv/api", "origin/main", "dev", List.of()))));
    when(repositoryReads.remoteUrl(Path.of("/srv/api")))
        .thenThrow(new IllegalStateException("no such remote"));

    assertThatThrownBy(() -> projects.of("https://host.test/group/api/-/merge_requests/4"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageEndingWith("; remote unread: {api=no such remote}");
  }

  @Test
  void namesTheProjectWhoseRemoteReachesTheHostByAnSshAlias() {
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of("api", new ProjectConfig("/srv/api", "origin/main", "dev", List.of()))));
    when(repositoryReads.remoteUrl(Path.of("/srv/api")))
        .thenReturn("git@github-work:group/api.git");

    assertThat(projects.of("https://github.com/group/api/pull/4")).isEqualTo("api");
  }

  @Nested
  class ProjectsOfOnePath {

    @BeforeEach
    void mirrorAndOriginShareOnePath() {
      when(config.load())
          .thenReturn(
              ConfigFile.defaults()
                  .withProjects(
                      new TreeMap<>(
                          Map.of(
                              "mirror",
                                  new ProjectConfig("/srv/mirror", "origin/main", "dev", List.of()),
                              "origin",
                                  new ProjectConfig(
                                      "/srv/origin", "origin/main", "dev", List.of())))));
      when(repositoryReads.remoteUrl(Path.of("/srv/mirror")))
          .thenReturn("git@mirror.test:group/api.git");
      when(repositoryReads.remoteUrl(Path.of("/srv/origin")))
          .thenReturn("git@host.test:group/api.git");
    }

    @Test
    void breaksTieBetweenProjectsOfOnePathByTheHostTheRequestIsOn() {
      assertThat(projects.of("https://host.test/group/api/-/merge_requests/4")).isEqualTo("origin");
    }

    @Test
    void namesTheFirstProjectOfOnePathWhenNoneIsOnTheHostTheRequestIsOn() {
      assertThat(projects.of("https://web.test/group/api/-/merge_requests/4")).isEqualTo("mirror");
    }
  }
}
