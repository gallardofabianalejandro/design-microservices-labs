package com.eshop.gateway;

import com.nacionservicios.emv.testing.architecture.HexagonalRules;
import com.nacionservicios.emv.testing.architecture.PlatformTaikai;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.junit.ArchTests;
import org.junit.jupiter.api.Test;

@AnalyzeClasses(packages = "com.eshop.gateway", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchTests hexagonal = ArchTests.in(HexagonalRules.class);

    @Test
    void nullMarked_whenInspectingDomainAndApplication_thenEveryPackageIsMarked() {
        HexagonalRules.assertNullMarked("com.eshop.gateway");
    }

    @Test
    void taikai_whenCheckingConventions_thenAllPass() {
        // HttpSecurity.build() y HandlerFilterFunction.filter declaran throws Exception: configs y filtros quedan fuera de la regla.
        PlatformTaikai.check(
                "com.eshop.gateway",
                ".+(Config|Guard)",
                "com.eshop.gateway.infrastructure.security.GatewaySecurityConfig",
                "com.eshop.gateway.infrastructure.gateway.CheckoutRateLimitFilter",
                "com.eshop.gateway.infrastructure.gateway.UpstreamFallbackFilter");
    }
}
