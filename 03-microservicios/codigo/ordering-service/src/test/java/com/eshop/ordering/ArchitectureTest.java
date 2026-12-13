package com.eshop.ordering;

import com.nacionservicios.emv.testing.architecture.HexagonalRules;
import com.nacionservicios.emv.testing.architecture.PlatformTaikai;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.junit.ArchTests;
import org.junit.jupiter.api.Test;

@AnalyzeClasses(packages = "com.eshop.ordering", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchTests hexagonal = ArchTests.in(HexagonalRules.class);

    @Test
    void nullMarked_whenInspectingDomainAndApplication_thenEveryPackageIsMarked() {
        HexagonalRules.assertNullMarked("com.eshop.ordering");
    }

    @Test
    void taikai_whenCheckingConventions_thenAllPass() {
        PlatformTaikai.check("com.eshop.ordering", ".+(Config|Guard)");
    }
}
