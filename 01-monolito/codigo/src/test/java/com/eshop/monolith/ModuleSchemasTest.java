package com.eshop.monolith;

import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Cada tabla que mapea un modulo vive en el schema con el nombre de ese modulo. */
class ModuleSchemasTest {

    private static final String BASE = "com.eshop.monolith.";

    @Test
    void entities_whenMappingTables_thenSchemaIsTheirModule() {
        var violations = new ArrayList<String>();
        var classes = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("com.eshop.monolith");
        for (JavaClass type : classes) {
            var name = type.getName();
            if (!name.startsWith(BASE) || type.isAnnotation()) {
                continue;
            }
            var module = name.substring(BASE.length()).split("\\.")[0];
            var reflected = type.reflect();
            var table = reflected.getAnnotation(Table.class);
            if (table != null && !table.schema().equals(module)) {
                violations.add(name + " mapea " + table.name() + " en el schema '" + table.schema() + "', no en '" + module + "'");
            }
            for (var field : reflected.getDeclaredFields()) {
                var collection = field.getAnnotation(CollectionTable.class);
                if (collection != null && !collection.schema().equals(module)) {
                    violations.add(name + "." + field.getName() + " usa " + collection.name() + " fuera del schema '" + module + "'");
                }
            }
        }
        assertThat(violations).isEmpty();
    }

    @Test
    void migration_whenListingSchemas_thenOneSchemaPerBusinessModule() {
        var modules = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("com.eshop.monolith")
                .stream()
                .map(JavaClass::getPackageName)
                .filter(pkg -> pkg.startsWith(BASE))
                .map(pkg -> pkg.substring(BASE.length()).split("\\.")[0])
                .filter(module -> !module.equals("shared"))
                .distinct()
                .sorted()
                .toList();
        assertThat(modules).containsExactly("basket", "catalog", "identity", "ordering");
    }
}
