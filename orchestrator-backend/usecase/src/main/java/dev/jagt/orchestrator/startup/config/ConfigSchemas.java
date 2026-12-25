package dev.jagt.orchestrator.startup.config;

import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AnnotationTypeFilter;

/** The {@link ConfigSchema} of a run with no application context. */
public final class ConfigSchemas {

  private static final String BASE_PACKAGE = "dev.jagt.orchestrator";

  private ConfigSchemas() {}

  /** Every {@code @ConfigurationProperties} record on the class path. */
  public static ConfigSchema ofClasspath() {
    ClassPathScanningCandidateComponentProvider scanner =
        new ClassPathScanningCandidateComponentProvider(false);
    scanner.addIncludeFilter(new AnnotationTypeFilter(ConfigurationProperties.class));
    DefaultListableBeanFactory records = new DefaultListableBeanFactory();
    for (BeanDefinition found : scanner.findCandidateComponents(BASE_PACKAGE)) {
      records.registerBeanDefinition(String.valueOf(found.getBeanClassName()), found);
    }
    return new ConfigSchema(records);
  }
}
