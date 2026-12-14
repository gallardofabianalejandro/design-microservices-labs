package com.eshop.bff;

import com.nacionservicios.emv.testing.architecture.HexagonalRules;
import com.nacionservicios.emv.testing.architecture.PlatformTaikai;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.junit.ArchTests;
import org.junit.jupiter.api.Test;

@AnalyzeClasses(packages = "com.eshop.bff", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchTests hexagonal = ArchTests.in(HexagonalRules.class);

    @Test
    void nullMarked_whenInspectingDomainAndApplication_thenEveryPackageIsMarked() {
        HexagonalRules.assertNullMarked("com.eshop.bff");
    }

    @Test
    void taikai_whenCheckingConventions_thenAllPass() {
        // HttpSecurity.build() declara throws Exception: las configs de seguridad quedan fuera de la regla.
        PlatformTaikai.check("com.eshop.bff", ".+(Config|Guard)"
        );
    }
}
