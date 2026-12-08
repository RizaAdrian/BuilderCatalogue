package org.work.buildercatalogue.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.work.buildercatalogue.adapter.out.catalogue.CatalogueApiAdapter;
import org.work.buildercatalogue.application.port.in.FindBuildableSetsUseCase;
import org.work.buildercatalogue.application.port.in.FindCollaboratorsUseCase;
import org.work.buildercatalogue.application.port.in.FindColourSubstitutionsUseCase;
import org.work.buildercatalogue.application.port.in.PlanCustomBuildUseCase;
import org.work.buildercatalogue.application.service.BuildableSetsService;
import org.work.buildercatalogue.application.service.CollaborationService;
import org.work.buildercatalogue.application.service.ColourSubstitutionService;
import org.work.buildercatalogue.application.service.CustomBuildService;
import org.work.buildercatalogue.domain.service.BuildabilityCalculator;
import org.work.buildercatalogue.domain.service.CollaborationFinder;
import org.work.buildercatalogue.domain.service.ColourSubstitutionFinder;
import org.work.buildercatalogue.domain.service.CustomBuildPlanner;

/**
 * The only place that knows how the hexagon is assembled. Domain and application classes carry no
 * Spring annotations; they are wired here.
 */
@Configuration
public class BeanConfig {

    /** Created by Spring. */
    public BeanConfig() {
    }

    /**
     * The outbound adapter, with the API base URL and timeouts taken from configuration. It
     * implements both outbound ports, so one cache is shared by all use cases.
     *
     * @param properties the {@code catalogue.api.*} settings
     * @return the adapter
     */
    @Bean
    CatalogueApiAdapter catalogueApiAdapter(CatalogueApiProperties properties) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(properties.connectTimeout());
        requestFactory.setReadTimeout(properties.readTimeout());
        RestClient restClient = RestClient.builder()
                .baseUrl(properties.baseUrl())
                .requestFactory(requestFactory)
                .build();
        return CatalogueApiAdapter.create(restClient);
    }

    /**
     * Domain service for the core question.
     *
     * @return a stateless calculator
     */
    @Bean
    BuildabilityCalculator buildabilityCalculator() {
        return new BuildabilityCalculator();
    }

    /**
     * Domain service for stretch goal 1, with no limit on group size.
     *
     * @return the finder
     */
    @Bean
    CollaborationFinder collaborationFinder() {
        return new CollaborationFinder();
    }

    /**
     * Domain service for stretch goal 2, with the default exact-search limit.
     *
     * @return the planner
     */
    @Bean
    CustomBuildPlanner customBuildPlanner() {
        return new CustomBuildPlanner();
    }

    /**
     * Use case for the core question, exposed as its inbound port.
     *
     * @param catalogue  both outbound ports
     * @param calculator the domain service
     * @return the use case
     */
    @Bean
    FindBuildableSetsUseCase findBuildableSetsUseCase(CatalogueApiAdapter catalogue, BuildabilityCalculator calculator) {
        return new BuildableSetsService(catalogue, catalogue, calculator);
    }

    /**
     * Use case for stretch goal 1, exposed as its inbound port.
     *
     * @param catalogue both outbound ports
     * @param finder    the domain service
     * @return the use case
     */
    @Bean
    FindCollaboratorsUseCase findCollaboratorsUseCase(CatalogueApiAdapter catalogue, CollaborationFinder finder) {
        return new CollaborationService(catalogue, catalogue, finder);
    }

    /**
     * Use case for stretch goal 2, exposed as its inbound port.
     *
     * @param catalogue the user port
     * @param planner   the domain service
     * @return the use case
     */
    @Bean
    PlanCustomBuildUseCase planCustomBuildUseCase(CatalogueApiAdapter catalogue, CustomBuildPlanner planner) {
        return new CustomBuildService(catalogue, planner);
    }

    /**
     * Domain service for stretch goal 3 (colour substitution).
     *
     * @return the finder
     */
    @Bean
    ColourSubstitutionFinder colourSubstitutionFinder() {
        return new ColourSubstitutionFinder();
    }

    /**
     * Use case for stretch goal 3 (colour substitution), exposed as its inbound port.
     *
     * @param catalogue both outbound ports
     * @param finder    the domain service
     * @return the use case
     */
    @Bean
    FindColourSubstitutionsUseCase findColourSubstitutionsUseCase(CatalogueApiAdapter catalogue,
                                                                  ColourSubstitutionFinder finder) {
        return new ColourSubstitutionService(catalogue, catalogue, finder);
    }
}
