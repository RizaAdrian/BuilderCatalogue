package org.work.buildercatalogue;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.work.buildercatalogue.application.port.in.FindColourSubstitutionsUseCase;
import org.work.buildercatalogue.application.service.ColourSubstitutionService;
import org.work.buildercatalogue.domain.service.ColourSubstitutionFinder;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class BuilderCatalogueApplicationTests {

    @Autowired
    private FindColourSubstitutionsUseCase findColourSubstitutionsUseCase;

    @Autowired
    private ColourSubstitutionFinder colourSubstitutionFinder;

    @Test
    void contextLoads() {
    }

    @Test
    void colourSubstitutionUseCaseIsWiredToItsService() {
        assertThat(findColourSubstitutionsUseCase).isInstanceOf(ColourSubstitutionService.class);
    }

    @Test
    void colourSubstitutionFinderBeanExists() {
        assertThat(colourSubstitutionFinder).isNotNull();
    }

}
