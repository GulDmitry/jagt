package dev.jagt.orchestrator.job.refine;

import dev.jagt.orchestrator.job.refine.source.RefineSource;
import dev.jagt.orchestrator.job.refine.source.RefineSources;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** The role's sources, every {@link RefineSource} bean, as one value. */
@Configuration
class RefineWiring {

  @Bean
  RefineSources refineSources(List<RefineSource> sources) {
    return new RefineSources(sources);
  }
}
