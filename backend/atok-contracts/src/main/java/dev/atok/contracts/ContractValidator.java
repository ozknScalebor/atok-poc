package dev.atok.contracts;

import com.networknt.schema.InputFormat;
import com.networknt.schema.JsonSchema;
import com.networknt.schema.JsonSchemaFactory;
import com.networknt.schema.SchemaLocation;
import com.networknt.schema.SchemaValidatorsConfig;
import com.networknt.schema.SpecVersion;
import com.networknt.schema.ValidationMessage;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Validates JSON documents against the AYDES contract schemas shipped in this module.
 * Thread-safe; compiled schemas are cached.
 */
public final class ContractValidator {

    public static final String BASE_URI = "https://contracts.atok.dev/aydes/v1/";
    public static final String OUTBOUND_ENVELOPE = "outbound/product-envelope.schema.json";

    private final JsonSchemaFactory factory = JsonSchemaFactory.getInstance(
            SpecVersion.VersionFlag.V202012,
            builder -> builder.schemaMappers(m -> m.mapPrefix(BASE_URI, "classpath:schemas/aydes/v1/")));

    private final SchemaValidatorsConfig config = SchemaValidatorsConfig.builder()
            .formatAssertionsEnabled(true)
            .build();

    private final Map<String, JsonSchema> cache = new ConcurrentHashMap<>();

    /** Validates {@code json} against the schema at {@code schemaPath} (relative to the contract root). */
    public List<String> validate(String schemaPath, String json) {
        JsonSchema schema = cache.computeIfAbsent(schemaPath,
                p -> factory.getSchema(SchemaLocation.of(BASE_URI + p), config));
        return schema.validate(json, InputFormat.JSON).stream()
                .sorted(Comparator.comparing(ValidationMessage::getMessage))
                .map(ValidationMessage::getMessage)
                .toList();
    }

    /** Validates an ATOK -> AYDES product envelope including its type-specific payload. */
    public List<String> validateOutbound(String envelopeJson) {
        return validate(OUTBOUND_ENVELOPE, envelopeJson);
    }
}
