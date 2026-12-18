package com.tennisclub.tennis_club_manager;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Reloads the logged-in user on every request, so a role change or a deleted
 * account takes effect at once instead of at the next login.
 * Not a @Component on purpose: SecurityConfig adds it to the security chain only.
 */
class SessionUserRefreshFilter extends OncePerRequestFilter {

    private final UserDetailsService userDetailsService;

    SessionUserRefreshFilter(UserDetailsService userDetailsService) {
        this.userDetailsService = userDetailsService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication current = SecurityContextHolder.getContext().getAuthentication();
        if (current != null && current.getPrincipal() instanceof CustomUserDetails user) {
            SecurityContext context = SecurityContextHolder.createEmptyContext();
            try {
                UserDetails fresh = userDetailsService.loadUserByUsername(user.getUsername());
                context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                        fresh, null, fresh.getAuthorities()));
            } catch (UsernameNotFoundException e) {
                // the account no longer exists: carry on as a guest
            }
            SecurityContextHolder.setContext(context);
        }
        chain.doFilter(request, response);
    }
}
