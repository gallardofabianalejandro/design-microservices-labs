package com.eshop.bff.api.graphql;

import static org.assertj.core.api.Assertions.assertThat;

import graphql.language.FieldDefinition;
import graphql.language.ObjectTypeDefinition;
import graphql.language.AstPrinter;
import graphql.schema.idl.SchemaParser;
import graphql.schema.idl.TypeDefinitionRegistry;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

/** El .graphqls es la fuente de verdad: este test fija los tipos y consultas que el BFF promete a los clientes. */
class BffSchemaContractTest {

    private static TypeDefinitionRegistry registry;

    @BeforeAll
    static void parseSchema() throws IOException {
        try (var in = new ClassPathResource("graphql/schema.graphqls").getInputStream()) {
            registry = new SchemaParser().parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    private static Map<String, String> fieldsOf(String type) {
        var definition = Objects.requireNonNull(registry.getTypeOrNull(type, ObjectTypeDefinition.class), type);
        return definition.getFieldDefinitions().stream()
                .collect(Collectors.toMap(FieldDefinition::getName, f -> AstPrinter.printAst(f.getType())));
    }

    @Test
    void query_whenParsed_thenExposesOnlyTheFiveReadOperations() {
        assertThat(fieldsOf("Query")).containsOnly(
                Map.entry("products", "ProductPage!"),
                Map.entry("product", "Product"),
                Map.entry("cart", "Cart"),
                Map.entry("orders", "[Order!]"),
                Map.entry("order", "Order"));
    }

    @Test
    void query_whenParsed_thenArgumentsAndDefaultsMatchContract() {
        var query = Objects.requireNonNull(registry.getTypeOrNull("Query", ObjectTypeDefinition.class));
        var products = query.getFieldDefinitions().stream().filter(f -> f.getName().equals("products")).findFirst().orElseThrow();
        var args = products.getInputValueDefinitions().stream()
                .collect(Collectors.toMap(a -> a.getName(), a -> AstPrinter.printAst(a.getType()) + "=" + AstPrinter.printAst(Objects.requireNonNull(a.getDefaultValue()))));
        assertThat(args).containsOnly(Map.entry("page", "Int=0"), Map.entry("size", "Int=20"));

        var product = query.getFieldDefinitions().stream().filter(f -> f.getName().equals("product")).findFirst().orElseThrow();
        assertThat(product.getInputValueDefinitions()).singleElement().satisfies(a -> {
            assertThat(a.getName()).isEqualTo("id");
            assertThat(AstPrinter.printAst(a.getType())).isEqualTo("ID!");
        });
    }

    @Test
    void schema_whenParsed_thenHasNoMutationOrSubscription() {
        assertThat(registry.getTypeOrNull("Mutation")).isNull();
        assertThat(registry.getTypeOrNull("Subscription")).isNull();
        assertThat(registry.schemaDefinition()).isEmpty();
    }

    @Test
    void product_whenParsed_thenHasCatalogFields() {
        assertThat(fieldsOf("Product")).containsOnly(
                Map.entry("id", "ID!"), Map.entry("name", "String!"), Map.entry("description", "String"),
                Map.entry("price", "String!"), Map.entry("currency", "String!"), Map.entry("imageUrl", "String"));
    }

    @Test
    void productPage_whenParsed_thenHasPagination() {
        assertThat(fieldsOf("ProductPage")).containsOnly(
                Map.entry("content", "[Product!]!"), Map.entry("page", "Int!"), Map.entry("size", "Int!"),
                Map.entry("totalElements", "Int!"), Map.entry("totalPages", "Int!"));
    }

    @Test
    void cart_whenParsed_thenItemsResolveProductAsNullable() {
        assertThat(fieldsOf("Cart")).containsOnly(
                Map.entry("items", "[CartItem!]!"), Map.entry("total", "String!"),
                Map.entry("currency", "String!"), Map.entry("version", "Int!"));
        assertThat(fieldsOf("CartItem")).containsOnly(
                Map.entry("productId", "ID!"), Map.entry("name", "String!"), Map.entry("unitPrice", "String!"),
                Map.entry("quantity", "Int!"), Map.entry("subtotal", "String!"), Map.entry("product", "Product"));
    }

    @Test
    void order_whenParsed_thenLinesAndRejectionReasonAreNullable() {
        assertThat(fieldsOf("Order")).containsOnly(
                Map.entry("id", "ID!"), Map.entry("status", "String!"), Map.entry("rejectionReason", "String"),
                Map.entry("total", "String!"), Map.entry("currency", "String!"), Map.entry("createdAt", "String!"),
                Map.entry("lines", "[OrderLine!]"));
        assertThat(fieldsOf("OrderLine")).containsOnly(
                Map.entry("productId", "ID!"), Map.entry("name", "String!"), Map.entry("unitPrice", "String!"),
                Map.entry("quantity", "Int!"), Map.entry("subtotal", "String!"));
    }

    @Test
    void schema_whenParsed_thenDefinesNoUnexpectedObjectTypes() {
        List<String> objects = registry.getTypes(ObjectTypeDefinition.class).stream().map(ObjectTypeDefinition::getName).toList();
        assertThat(objects).containsExactlyInAnyOrder("Query", "Product", "ProductPage", "Cart", "CartItem", "Order", "OrderLine");
    }
}
