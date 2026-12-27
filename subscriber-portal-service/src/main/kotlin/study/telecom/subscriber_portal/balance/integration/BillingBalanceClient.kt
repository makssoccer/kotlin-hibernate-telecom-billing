package study.telecom.subscriber_portal.balance.integration

import java.math.BigDecimal
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpStatus
import org.springframework.http.converter.HttpMessageConversionException
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientException
import org.springframework.web.client.RestClientResponseException

@Component
class BillingBalanceClient(
    builder: RestClient.Builder,
    @Value("\${portal.billing.base-url}") baseUrl: String
) {
    class Unavailable(cause: Throwable? = null) : RuntimeException(cause)

    private class BillingBalance {
        var accountId: Long? = null
        var balance: BigDecimal? = null
    }

    private val client = builder.baseUrl(baseUrl).build()

    fun findBalance(accountId: Long): BigDecimal? {
        val response = try {
            client.get().uri("/api/billing-accounts/{accountId}/balance", accountId)
                .retrieve().toEntity(BillingBalance::class.java)
        } catch (e: Exception) {
            when {
                e is RestClientResponseException -> {
                    if (e.statusCode == HttpStatus.NOT_FOUND) return null
                    throw Unavailable(e)
                }
                e is RestClientException || e is HttpMessageConversionException -> throw Unavailable(e)
                else -> throw e
            }
        }
        val body = response.body
        if (response.statusCode != HttpStatus.OK || body?.accountId != accountId) throw Unavailable()
        return body.balance ?: throw Unavailable()
    }
}
