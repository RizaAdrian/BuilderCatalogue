package org.work.buildercatalogue.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * The {@code catalogue.api.*} settings from {@code application.properties}.
 *
 * <p>Known limitation (audit 09): {@code baseUrl} isn't validated, so a missing value only fails
 * on the first request, not at startup.
 *
 * @param baseUrl        the catalogue API root, e.g. {@code https://d30r5p5favh3z8.cloudfront.net}
 * @param connectTimeout how long to wait for a connection; defaults to 5 seconds
 * @param readTimeout    how long to wait for a response; defaults to 10 seconds
 */
@ConfigurationProperties("catalogue.api")
public record CatalogueApiProperties(String baseUrl,
                                     @DefaultValue("5s") Duration connectTimeout,
                                     @DefaultValue("10s") Duration readTimeout) {
}
