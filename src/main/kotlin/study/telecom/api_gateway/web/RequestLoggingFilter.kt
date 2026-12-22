package study.telecom.api_gateway.web

import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import java.util.concurrent.TimeUnit
import org.slf4j.LoggerFactory
import org.springframework.core.Ordered
import org.springframework.core.annotation.Order
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
class RequestLoggingFilter : OncePerRequestFilter() {
    private val requestLog = LoggerFactory.getLogger(RequestLoggingFilter::class.java)
    private val pathParameters = Regex("(?:;|%3B)[^/]*", RegexOption.IGNORE_CASE)

    override fun shouldNotFilterErrorDispatch(): Boolean = true

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain
    ) {

        val path = pathParameters.replace(request.requestURI, "")
        val startedAt = System.nanoTime()
        var completed = false
        try {
            filterChain.doFilter(request, response)
            completed = true
        } finally {
            // До отправки ответа необработанное исключение даёт 500 вместо начального статуса 200.
            val status = if (completed || response.isCommitted) response.status else HttpServletResponse.SC_INTERNAL_SERVER_ERROR
            val elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt)
            val outcome = if (completed) "" else " outcome=aborted"
            requestLog.info("method={} path={} status={} durationMs={}{}", request.method, path, status, elapsedMs, outcome)
        }
    }
}
