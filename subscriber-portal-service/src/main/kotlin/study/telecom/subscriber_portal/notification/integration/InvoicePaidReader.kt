package study.telecom.subscriber_portal.notification.integration

import java.time.Instant
import java.time.format.DateTimeParseException
import org.springframework.stereotype.Component
import study.telecom.subscriber_portal.notification.integration.dto.InvoicePaid
import tools.jackson.core.JacksonException
import tools.jackson.core.JsonParser
import tools.jackson.core.JsonToken
import tools.jackson.databind.DeserializationContext
import tools.jackson.databind.DeserializationFeature
import tools.jackson.databind.MapperFeature
import tools.jackson.databind.ValueDeserializer
import tools.jackson.databind.cfg.CoercionAction
import tools.jackson.databind.cfg.CoercionInputShape
import tools.jackson.databind.json.JsonMapper
import tools.jackson.databind.module.SimpleModule
import tools.jackson.databind.type.LogicalType

@Component
class InvoicePaidReader(json: JsonMapper) {
    private val reader = json.rebuild()
        .disable(MapperFeature.ALLOW_COERCION_OF_SCALARS)
        .disable(
            DeserializationFeature.ACCEPT_FLOAT_AS_INT,
            DeserializationFeature.UNWRAP_SINGLE_VALUE_ARRAYS,
            DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES
        )
        .withCoercionConfig(LogicalType.Integer) { config ->
            config.setCoercion(CoercionInputShape.String, CoercionAction.Fail)
                .setCoercion(CoercionInputShape.EmptyString, CoercionAction.Fail)
                .setCoercion(CoercionInputShape.Float, CoercionAction.Fail)
        }
        .enable(
            DeserializationFeature.FAIL_ON_TRAILING_TOKENS,
            DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES,
            DeserializationFeature.FAIL_ON_NULL_CREATOR_PROPERTIES,
            DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES
        )
        .addModule(
            SimpleModule("StrictInvoicePaid")
                .addDeserializer(Instant::class.java, IsoInstantDeserializer())
        )
        .build().readerFor(InvoicePaid::class.java)

    private val fieldReader = json.reader().with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)

    fun read(payload: String): InvoicePaid? = reader.readValue<InvoicePaid>(payload)

    fun findMissingField(payload: String?): String? {
        val body = try {
            payload?.let(fieldReader::readTree)
        } catch (_: JacksonException) {
            null
        }
        if (body == null || !body.isObject) return null
        return requiredFields.firstOrNull { !body.hasNonNull(it) }
    }

    private class IsoInstantDeserializer : ValueDeserializer<Instant>() {
        override fun deserialize(parser: JsonParser, context: DeserializationContext): Instant {
            if (parser.hasToken(JsonToken.VALUE_STRING)) {
                try {
                    return Instant.parse(parser.getString())
                } catch (_: DateTimeParseException) {
                    return context.reportInputMismatch(Instant::class.java, "Expected ISO 8601 instant")
                }
            }
            return context.reportInputMismatch(Instant::class.java, "Expected ISO 8601 instant as a string")
        }
    }

    private companion object {
        val requiredFields = listOf("accountId", "invoiceId", "paidAt")
    }
}
