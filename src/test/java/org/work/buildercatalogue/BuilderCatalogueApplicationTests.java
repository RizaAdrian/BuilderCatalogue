package org.work.buildercatalogue;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.work.buildercatalogue.application.port.in.FindColourSubstitutionsUseCase;
import org.work.buildercatalogue.application.service.ColourSubstitutionService;
import org.work.buildercatalogue.domain.service.ColourSubstitutionFinder;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class BuilderCatalogueApplicationTests {

    @Autowired
    private FindColourSubstitutionsUseCase findColourSubstitutionsUseCase;

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping handlerMapping;

    @Autowired
    private ColourSubstitutionFinder colourSubstitutionFinder;

    @Test
    void contextLoads() {
    }

    /** On Java 21 only a public static main is an entry point: `java -jar` and the Boot repackage need it. */
    @Test
    void mainIsAPublicStaticEntryPoint() throws NoSuchMethodException {
        Method main = BuilderCatalogueApplication.class.getDeclaredMethod("main", String[].class);

        assertThat(Modifier.isPublic(main.getModifiers())).as("main is public").isTrue();
        assertThat(Modifier.isStatic(main.getModifiers())).as("main is static").isTrue();
    }

    @Test
    void colourSubstitutionUseCaseIsWiredToItsService() {
        assertThat(findColourSubstitutionsUseCase).isInstanceOf(ColourSubstitutionService.class);
    }

    @Test
    void colourSubstitutionFinderBeanExists() {
        assertThat(colourSubstitutionFinder).isNotNull();
    }

    @Test
    void colourSubstitutionsRouteIsRegistered() {
        assertThat(handlerMapping.getHandlerMethods().keySet())
                .anySatisfy(info -> {
                    assertThat(info.getMethodsCondition().getMethods())
                            .containsExactly(org.springframework.web.bind.annotation.RequestMethod.GET);
                    assertThat(info.getPathPatternsCondition().getPatternValues())
                            .containsExactly("/api/users/{username}/colour-substitutions");
                });
    }
}
