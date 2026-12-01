package com.shop.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shop.exception.ApiProblems;
import com.shop.model.User;
import com.shop.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;

/**
 * Re-validates the session user against the database on every request so that blocking a user
 * (or changing their role) takes effect immediately instead of when the session expires.
 * Not a Spring bean on purpose: it is registered only inside the security filter chain.
 */
public class ActiveAccountFilter extends OncePerRequestFilter {

    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;

    public ActiveAccountFilter(UserRepository userRepository, ObjectMapper objectMapper) {
        this.userRepository = userRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && auth.getPrincipal() instanceof ShopUserPrincipal principal) {
            Optional<User> fresh = userRepository.findById(principal.getId());
            if (fresh.isEmpty() || !User.STATUS_ACTIVE.equals(fresh.get().getStatus())) {
                boolean blocked = fresh.isPresent();
                HttpSession session = request.getSession(false);
                if (session != null) {
                    session.invalidate();
                }
                SecurityContextHolder.clearContext();
                response.setStatus(blocked ? HttpStatus.FORBIDDEN.value() : HttpStatus.UNAUTHORIZED.value());
                response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
                objectMapper.writeValue(response.getOutputStream(), blocked
                        ? ApiProblems.of(HttpStatus.FORBIDDEN, "ACCOUNT_BLOCKED", "This account is blocked")
                        : ApiProblems.of(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Authentication required"));
                return;
            }
            ShopUserPrincipal current = ShopUserPrincipal.from(fresh.get());
            current.eraseCredentials();
            if (current.getRole() != principal.getRole()) {
                // Role changed since login: use the current role for this request.
                SecurityContext ctx = SecurityContextHolder.createEmptyContext();
                ctx.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                        current, null, current.getAuthorities()));
                SecurityContextHolder.setContext(ctx);
            }
        }
        chain.doFilter(request, response);
    }
}
