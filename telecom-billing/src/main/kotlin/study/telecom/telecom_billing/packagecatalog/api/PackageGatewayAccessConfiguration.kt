package study.telecom.telecom_billing.packagecatalog.api

import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import java.nio.charset.StandardCharsets.UTF_8
import java.security.MessageDigest
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Configuration
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.method.HandlerMethod
import org.springframework.web.servlet.config.annotation.InterceptorRegistry
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer
import org.springframework.web.servlet.HandlerInterceptor

@Configuration(proxyBeanMethods = false)
class PackageGatewayAccessConfiguration(
    @Value("\${telecom.gateway.key:}") private val gatewayKey: String
) : WebMvcConfigurer {
    override fun addInterceptors(registry: InterceptorRegistry) {
        registry.addInterceptor(PackageGatewayKeyInterceptor(gatewayKey))
    }
}

private class PackageGatewayKeyInterceptor(gatewayKey: String) : HandlerInterceptor {
    private val expectedKey = gatewayKey.takeUnless { it.isBlank() || ',' in it }?.toByteArray(UTF_8)

    override fun preHandle(request: HttpServletRequest, response: HttpServletResponse, handler: Any): Boolean {
        // Spring выбирает тот же @GetMapping и для неявного HEAD.
        if (handler !is HandlerMethod || handler.beanType != TelecomPackageController::class.java ||
            !handler.hasMethodAnnotation(GetMapping::class.java)
        ) return true

        val suppliedKey = request.getHeaders("X-Gateway-Key")?.toList()?.singleOrNull()
        if (expectedKey != null && suppliedKey != null && ',' !in suppliedKey &&
            MessageDigest.isEqual(expectedKey, suppliedKey.toByteArray(UTF_8))
        ) return true

        response.status = HttpServletResponse.SC_FORBIDDEN
        return false
    }
}
