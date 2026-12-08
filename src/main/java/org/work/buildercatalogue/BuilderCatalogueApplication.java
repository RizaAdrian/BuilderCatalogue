package org.work.buildercatalogue;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Builder Catalogue service: answers the README's questions about which sets users can build.
 * See {@code .claude/docs/builder-catalogue.md}.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class BuilderCatalogueApplication {

    /** Created by Spring. */
    public BuilderCatalogueApplication() {
    }

    /**
     * Starts the service on port 8080.
     *
     * @param args command-line arguments, passed to Spring Boot
     */
    public static void main(String[] args) {
        SpringApplication.run(BuilderCatalogueApplication.class, args);
    }

}
