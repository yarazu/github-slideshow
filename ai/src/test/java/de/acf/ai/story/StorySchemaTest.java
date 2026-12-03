package de.acf.ai.story;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import de.acf.ai.testing.TestStories;
import org.junit.jupiter.api.Test;

import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class StorySchemaTest {

    /** Schlüsselwörter, die die strukturierte Ausgabe laut Doku unterstützt (Auszug, den wir nutzen). */
    private static final Set<String> SUPPORTED = Set.of("type", "properties", "required", "additionalProperties",
            "items", "enum", "description");

    private static final StoryCatalog CATALOG = new StoryCatalog("de",
            List.of(new StoryCatalog.Option("max", "Mensch"), new StoryCatalog.Option("nova", "Drohne")),
            List.of(new StoryCatalog.Option("wohnzimmer", "a"), new StoryCatalog.Option("zukunftsstadt", "b")),
            List.of(new StoryCatalog.Option("portal", "c")));

    @Test
    void schemaUsesOnlySupportedKeywordsAndClosedObjects() {
        JsonNode schema = new ObjectMapper().valueToTree(StorySchema.build(CATALOG));
        checkNode(schema, "$");
    }

    private void checkNode(JsonNode node, String path) {
        for (Iterator<String> it = node.fieldNames(); it.hasNext(); ) {
            String key = it.next();
            assertThat(SUPPORTED).as("Schlüsselwort %s in %s", key, path).contains(key);
        }
        if ("object".equals(node.path("type").asText())) {
            assertThat(node.get("additionalProperties").asBoolean(true)).as(path).isFalse();
            for (JsonNode required : node.get("required")) {
                assertThat(node.get("properties").has(required.asText())).as(path + " required").isTrue();
            }
            node.get("properties").properties().forEach(e -> checkNode(e.getValue(), path + "." + e.getKey()));
        }
        if (node.has("items")) {
            checkNode(node.get("items"), path + "[]");
        }
    }

    @Test
    void validTestStoryOnlyUsesFieldsAndValuesOfTheSchema() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        JsonNode schema = mapper.valueToTree(StorySchema.build(CATALOG));
        JsonNode story = mapper.readTree(TestStories.valid("T", 2));
        conforms(story, schema, "$");
    }

    private void conforms(JsonNode value, JsonNode schema, String path) {
        if (schema.has("enum")) {
            assertThat(schema.get("enum").toString()).as(path).contains(value.toString());
        }
        switch (schema.get("type").asText()) {
            case "object" -> {
                for (JsonNode required : schema.get("required")) {
                    assertThat(value.has(required.asText())).as(path + "." + required.asText()).isTrue();
                }
                value.properties().forEach(e -> {
                    assertThat(schema.get("properties").has(e.getKey())).as(path + "." + e.getKey()).isTrue();
                    conforms(e.getValue(), schema.get("properties").get(e.getKey()), path + "." + e.getKey());
                });
            }
            case "array" -> value.forEach(item -> conforms(item, schema.get("items"), path + "[]"));
            case "string" -> assertThat(value.isTextual()).as(path).isTrue();
            case "number" -> assertThat(value.isNumber()).as(path).isTrue();
            case "integer" -> assertThat(value.isIntegralNumber()).as(path).isTrue();
            default -> throw new AssertionError("unerwarteter Typ in " + path);
        }
    }

    @Test
    void enumValuesUseTheJsonSpellingOfTheStoryFormat() {
        Map<String, Object> schema = StorySchema.build(CATALOG);
        String text = schema.toString();
        assertThat(text).contains("push-in", "from-left", "einfuehrung", "hoehepunkt", "surprised", "walk");
    }
}
