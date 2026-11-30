package com.petcare.backend.security

import io.jsonwebtoken.JwtException
import jakarta.servlet.FilterChain
import jakarta.servlet.ServletException
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import org.springframework.beans.factory.annotation.Value
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter

@Component
class JwtAuthFilter(
    private val jwtService: JwtService,
    @param:Value("\${petcare.vetinfo.token:}") private val clinicToken: String,
) : OncePerRequestFilter() {
    @Throws(ServletException::class, IOException::class)
    protected override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain,
    ) {
        val header = request.getHeader("Authorization")
        if (header != null && header.startsWith(BEARER_PREFIX) && SecurityContextHolder.getContext().getAuthentication() == null) {
            try {
                val token = header.substring(BEARER_PREFIX.length)
                val clinic = clinicToken.length >= 32 && MessageDigest.isEqual(
                    clinicToken.toByteArray(StandardCharsets.UTF_8),
                    token.toByteArray(StandardCharsets.UTF_8),
                )
                val subject = if (clinic) "vet-clinic" else jwtService.extractSubject(token)
                val authentication = UsernamePasswordAuthenticationToken(
                    subject,
                    null,
                    listOf(SimpleGrantedAuthority(if (clinic) "ROLE_VET_CLINIC" else "ROLE_USER")),
                )
                authentication.setDetails(WebAuthenticationDetailsSource().buildDetails(request))
                SecurityContextHolder.getContext().setAuthentication(authentication)
            } catch (e: JwtException) {
                SecurityContextHolder.clearContext()
            } catch (e: IllegalArgumentException) {
                SecurityContextHolder.clearContext()
            }
        }
        filterChain.doFilter(request, response)
    }

    companion object {
        private const val BEARER_PREFIX: String = "Bearer "
    }
}
