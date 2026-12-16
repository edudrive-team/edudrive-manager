package com.edudrive.booking.support;

import java.net.URI;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;

/** Refuse une base de production avant la création du DataSource et l'exécution de Flyway. */
@TestConfiguration(proxyBeanMethods = false)
public class TestDatabaseGuard {
  public static void requireTestUrl(String url) {
    if (url == null || !url.startsWith("jdbc:postgresql://"))
      throw new IllegalStateException("PostgreSQL de test obligatoire.");
    String database = URI.create(url.substring(5)).getPath();
    if (database == null || !database.endsWith("_test"))
      throw new IllegalStateException("La base de test doit finir par _test.");
  }

  @Bean
  static BeanFactoryPostProcessor requireSeparateDatabase(Environment environment) {
    requireTestUrl(environment.getRequiredProperty("spring.datasource.url"));
    return beanFactory -> {};
  }
}
