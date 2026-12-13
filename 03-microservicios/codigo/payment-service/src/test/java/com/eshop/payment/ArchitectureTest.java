package com.eshop.payment;

import com.nacionservicios.emv.testing.architecture.HexagonalRules;
import com.nacionservicios.emv.testing.architecture.PlatformTaikai;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.junit.ArchTests;
import org.junit.jupiter.api.Test;

@AnalyzeClasses(packages = "com.eshop.payment", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchTests hexagonal = ArchTests.in(HexagonalRules.class);

    @Test
    void nullMarked_whenInspectingDomainAndApplication_thenEveryPackageIsMarked() {
        HexagonalRules.assertNullMarked("com.eshop.payment");
    }

    @Test
    void taikai_whenCheckingConventions_thenAllPass() {
        // HttpSecurity.build() declara throws Exception: la config de seguridad queda fuera de esa regla.
        PlatformTaikai.check(
                "com.eshop.payment",
                ".+(Config|Guard)",
                "com.eshop.payment.infrastructure.config.InternalSecurityConfig");
    }
}
