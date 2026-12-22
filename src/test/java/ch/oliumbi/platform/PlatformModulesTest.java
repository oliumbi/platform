package ch.oliumbi.platform;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

class PlatformModulesTest {

    @Test
    void modulesRespectDeclaredBoundaries() {
        ApplicationModules.of(PlatformApplication.class).verify();
    }
}
