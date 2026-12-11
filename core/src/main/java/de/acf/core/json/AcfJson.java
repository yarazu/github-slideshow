package de.acf.core.json;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.JsonLocation;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.deser.std.StdScalarDeserializer;
import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import com.fasterxml.jackson.databind.exc.UnrecognizedPropertyException;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.databind.ser.std.StdSerializer;
import de.acf.core.story.Action;
import de.acf.core.story.CameraMove;
import de.acf.core.story.Emotion;
import de.acf.core.story.Entrance;
import de.acf.core.story.StoryBeat;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Gemeinsame JSON-Konfiguration für alle Austauschformate.
 * Aufzählungswerte werden kleingeschrieben mit Bindestrich geschrieben
 * ("push-in", "from-left"); beim Lesen sind Groß-/Kleinschreibung und
 * Unterstrich statt Bindestrich egal. Unbekannte Felder sind ein Fehler,
 * damit Tippfehler auffallen.
 */
public final class AcfJson {

    private static final ObjectMapper MAPPER = createMapper();

    private AcfJson() {
    }

    public static ObjectMapper mapper() {
        return MAPPER;
    }

    /** Liest eine JSON-Datei; Fehler werden als verständliche {@link JsonFormatException} gemeldet. */
    public static <T> T read(Path file, Class<T> type, String what) {
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            return MAPPER.readValue(reader, type);
        } catch (NoSuchFileException e) {
            throw new JsonFormatException(what + " nicht gefunden: " + file);
        } catch (JsonProcessingException e) {
            throw new JsonFormatException(describe(what + " " + file, e), e);
        } catch (IOException e) {
            throw new JsonFormatException(what + " konnte nicht gelesen werden: " + file
                    + " (" + e.getMessage() + ")", e);
        }
    }

    /** Liest JSON aus einem Text; {@code source} beschreibt die Herkunft für Fehlermeldungen. */
    public static <T> T parse(String json, Class<T> type, String source) {
        try {
            return MAPPER.readValue(json, type);
        } catch (JsonProcessingException e) {
            throw new JsonFormatException(describe(source, e), e);
        }
    }

    public static String write(Object value) {
        try {
            return MAPPER.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new JsonFormatException("JSON konnte nicht erzeugt werden: " + e.getOriginalMessage(), e);
        }
    }

    /** JSON-Schreibweise eines Aufzählungswerts, z. B. {@code PUSH_IN -> "push-in"}. */
    public static String jsonName(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    static String describe(String source, JsonProcessingException e) {
        StringBuilder message = new StringBuilder(source).append(" hat ein ungültiges Format");
        JsonLocation location = e.getLocation();
        if (location != null && location.getLineNr() > 0) {
            message.append(" (Zeile ").append(location.getLineNr())
                    .append(", Spalte ").append(location.getColumnNr()).append(')');
        }
        if (e instanceof JsonMappingException mapping && !mapping.getPath().isEmpty()) {
            message.append(" bei '").append(path(mapping)).append('\'');
        }
        message.append(": ").append(shortMessage(e));
        return message.toString();
    }

    private static String path(JsonMappingException e) {
        StringBuilder path = new StringBuilder();
        for (JsonMappingException.Reference ref : e.getPath()) {
            if (ref.getFieldName() != null) {
                if (!path.isEmpty()) {
                    path.append('.');
                }
                path.append(ref.getFieldName());
            } else if (ref.getIndex() >= 0) {
                path.append('[').append(ref.getIndex()).append(']');
            }
        }
        return path.toString();
    }

    private static String shortMessage(JsonProcessingException e) {
        if (e instanceof UnrecognizedPropertyException unknown) {
            return "Unbekanntes Feld '" + unknown.getPropertyName() + "'";
        }
        String original = e.getOriginalMessage();
        if (original == null) {
            return e.getClass().getSimpleName();
        }
        int newline = original.indexOf('\n');
        return newline > 0 ? original.substring(0, newline) : original;
    }

    private static ObjectMapper createMapper() {
        SimpleModule enums = new SimpleModule("acf-enums");
        registerEnum(enums, Emotion.class);
        registerEnum(enums, Action.class);
        registerEnum(enums, CameraMove.class);
        registerEnum(enums, Entrance.class);
        registerEnum(enums, StoryBeat.class);
        registerEnum(enums, de.acf.core.story.Gesture.class);
        registerEnum(enums, de.acf.core.story.HeadMove.class);
        registerEnum(enums, de.acf.core.story.Transition.class);
        registerEnum(enums, de.acf.core.story.TimeOfDay.class);
        registerEnum(enums, de.acf.core.story.AnimationStyle.class);
        registerEnum(enums, de.acf.core.character.BodyType.class);
        registerEnum(enums, de.acf.core.character.AgeGroup.class);
        registerEnum(enums, de.acf.core.character.HairStyle.class);
        registerEnum(enums, de.acf.core.character.TopStyle.class);
        registerEnum(enums, de.acf.core.character.BottomStyle.class);
        return JsonMapper.builder()
                .addModule(enums)
                .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
                .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                .enable(SerializationFeature.INDENT_OUTPUT)
                .defaultPropertyInclusion(com.fasterxml.jackson.annotation.JsonInclude.Value.construct(
                        com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL,
                        com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL))
                .build();
    }

    private static <E extends Enum<E>> void registerEnum(SimpleModule module, Class<E> type) {
        module.addDeserializer(type, new LenientEnumDeserializer<>(type));
        module.addSerializer(type, new StdSerializer<>(type) {
            @Override
            public void serialize(E value, JsonGenerator gen, SerializerProvider provider) throws IOException {
                gen.writeString(jsonName(value));
            }
        });
    }

    private static final class LenientEnumDeserializer<E extends Enum<E>> extends StdScalarDeserializer<E> {

        private final Class<E> type;

        LenientEnumDeserializer(Class<E> type) {
            super(type);
            this.type = type;
        }

        @Override
        public E deserialize(JsonParser parser, DeserializationContext context) throws IOException {
            String raw = parser.getValueAsString();
            if (raw == null) {
                throw InvalidFormatException.from(parser, "Text erwartet. Erlaubt: " + allowed(), null, type);
            }
            String key = raw.trim().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
            for (E constant : type.getEnumConstants()) {
                if (constant.name().equals(key)) {
                    return constant;
                }
            }
            throw InvalidFormatException.from(parser,
                    "Unbekannter Wert '" + raw + "'. Erlaubt: " + allowed(), raw, type);
        }

        private String allowed() {
            return Arrays.stream(type.getEnumConstants())
                    .map(AcfJson::jsonName)
                    .collect(Collectors.joining(", "));
        }
    }
}
