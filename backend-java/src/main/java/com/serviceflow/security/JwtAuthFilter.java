package com.serviceflow.security;

import com.serviceflow.domain.User;
import com.serviceflow.repo.UserRepository;
import com.serviceflow.web.ApiResponses;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/** Authenticates requests carrying "Authorization: Bearer <jwt>"; anonymous requests pass through untouched. */
public class JwtAuthFilter extends OncePerRequestFilter {

    private final JwtService jwt;
    private final UserRepository users;

    public JwtAuthFilter(JwtService jwt, UserRepository users) {
        this.jwt = jwt;
        this.users = users;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.regionMatches(true, 0, "Bearer ", 0, 7)) {
            try {
                long id = jwt.parseUserId(header.substring(7).trim());
                User user = users.findById(id).filter(u -> u.isActive).orElseThrow(() -> new JwtException("unknown or inactive user"));
                var auth = new UsernamePasswordAuthenticationToken(
                        new UserPrincipal(user.id, user.role), null,
                        List.of(new SimpleGrantedAuthority("ROLE_" + user.role.toUpperCase(Locale.ROOT))));
                SecurityContextHolder.getContext().setAuthentication(auth);
            } catch (JwtException | IllegalArgumentException e) {
                SecurityContextHolder.clearContext();
                response.setHeader("WWW-Authenticate", "Bearer");
                ApiResponses.error(response, 401, "Could not validate credentials");
                return;
            }
        }
        chain.doFilter(request, response);
    }
}
