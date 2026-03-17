package com.sonyamin58.bankmini.api.config;

import com.sonyamin58.bankmini.api.controller.AuthController;
import com.sonyamin58.bankmini.api.utils.JwtUtil;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private static final Logger LOGGER = LoggerFactory.getLogger(AuthController.class);

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private UserDetailsService userDetailsService;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
        String requestPath = request.getRequestURI();
        String method = request.getMethod();
        
        // Skip JWT filter for OPTIONS requests (CORS preflight)
        if ("OPTIONS".equalsIgnoreCase(method)) {
            LOGGER.info("Skipping JWT filter for OPTIONS request: {}", requestPath);
            filterChain.doFilter(request, response);
            return;
        }
        
        // Skip JWT filter for public endpoints (auth endpoints don't need JWT)
        if (requestPath.startsWith("/api/auth/")) {
            LOGGER.info("Skipping JWT filter for public endpoint: {} {}", method, requestPath);
            filterChain.doFilter(request, response);
            return;
        }
        
        // Skip JWT filter for Swagger/OpenAPI endpoints
        if (requestPath.startsWith("/swagger-ui") || 
            requestPath.startsWith("/v3/api-docs") || 
            requestPath.startsWith("/actuator")) {
            LOGGER.info("Skipping JWT filter for Swagger/Actuator endpoint: {} {}", method, requestPath);
            filterChain.doFilter(request, response);
            return;
        }
        
        LOGGER.info("JWT Filter processing request: {} {}", method, requestPath);
        
        String authorizationHeader = request.getHeader("Authorization");
        LOGGER.info("Authorization header: {}", authorizationHeader);

        String userId = null;
        String username = null;
        String jwt = null;

        if (authorizationHeader != null && authorizationHeader.startsWith("Bearer ")) {
            jwt = authorizationHeader.substring(7);
            try {
                username = jwtUtil.extractUsername(jwt);
                userId = jwtUtil.extractSubject(jwt);
                LOGGER.info("Username extracted from JWT: {}", username);
            } catch (Exception e) {
                LOGGER.error("Error extracting username from JWT: {}", e.getMessage());
                response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Invalid JWT Token");
                return;
            }
        }
        
        if (username != null && SecurityContextHolder.getContext().getAuthentication() == null) {
            UserDetails userDetails = this.userDetailsService.loadUserByUsername(username);
            LOGGER.info("UserDetails loaded: {}", userDetails.getUsername());
            if (jwtUtil.validateToken(jwt, userDetails)) {
                UsernamePasswordAuthenticationToken usernamePasswordAuthenticationToken = new UsernamePasswordAuthenticationToken(
                        userDetails, null, userDetails.getAuthorities());
                Map<String, Object> details = new HashMap<>();
                details.put("userId", userId);
                details.put("username", userDetails.getUsername());
                usernamePasswordAuthenticationToken.setDetails(details);
                SecurityContextHolder.getContext().setAuthentication(usernamePasswordAuthenticationToken);
                LOGGER.info("Authentication set in SecurityContext for user: {}", username);
            } else {
                LOGGER.warn("JWT token validation failed for user: {}", username);
            }
        } else if (username == null) {
            LOGGER.info("No JWT token found, proceeding without authentication");
        }
        
        filterChain.doFilter(request, response);
    }
}
