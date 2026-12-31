package com.campusconnect.security;

import com.campusconnect.repository.AccountRepository;
import com.campusconnect.service.Accounts;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.*;
import java.io.IOException;
import org.springframework.context.annotation.*;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.csrf.*;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {
    @Bean
    PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(12); }

    @Bean
    UserDetailsService userDetails(AccountRepository users) {
        return value -> users.findByEmail(Accounts.normalize(value))
                .map(account -> User.withUsername(account.email).password(account.passwordHash)
                        .roles(account.role.name()).disabled(!account.enabled).build())
                .orElseThrow(() -> new UsernameNotFoundException("Account unavailable"));
    }

    @Bean
    SecurityFilterChain security(HttpSecurity http, AccountRepository users, CsrfTokenRepository tokenRepository)
            throws Exception {
        RequestMatcher api = request -> request.getRequestURI().substring(request.getContextPath().length()).startsWith("/api/");
        http.authorizeHttpRequests(rules -> rules
                .dispatcherTypeMatchers(DispatcherType.ERROR, DispatcherType.FORWARD).permitAll()
                .requestMatchers("/", "/login", "/register", "/error", "/css/**", "/js/**", "/images/**", "/healthz").permitAll()
                .requestMatchers(HttpMethod.GET, "/events/**", "/certificates/verify/**",
                        "/api/events", "/api/events/{id:[0-9]+}", "/api/events/{id}/results", "/api/certificates/verify/**",
                        "/api/departments", "/api/categories", "/api/auth/csrf").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/auth/register").permitAll()
                .requestMatchers("/admin/**", "/api/admin/**").hasRole("ADMIN")
                .requestMatchers("/manage/**").hasAnyRole("ORGANIZER", "ADMIN")
                .requestMatchers("/student/**", "/check-in/**").hasRole("STUDENT")
                .anyRequest().authenticated())
            .formLogin(login -> login.loginPage("/login").usernameParameter("email").defaultSuccessUrl("/dashboard"))
            .logout(logout -> logout.logoutSuccessUrl("/?logout").deleteCookies("JSESSIONID"))
            .csrf(csrf -> csrf.csrfTokenRepository(tokenRepository)
                .csrfTokenRequestHandler(new BrowserCsrfHandler()))
            .exceptionHandling(errors -> errors
                .defaultAuthenticationEntryPointFor((request, response, error) -> writeError(response, 401, "Sign in to continue."), api)
                .accessDeniedHandler((request, response, error) -> {
                    if (api.matches(request)) writeError(response, 403, "Access denied or CSRF token missing.");
                    else response.sendError(403);
                }))
            .addFilterBefore(new ActiveAccountFilter(users), AuthorizationFilter.class);
        return http.build();
    }

    @Bean
    @Profile("dev")
    CsrfTokenRepository developmentCsrf() { return CookieCsrfTokenRepository.withHttpOnlyFalse(); }

    @Bean
    @Profile("!dev")
    CsrfTokenRepository sessionCsrf() { return new HttpSessionCsrfTokenRepository(); }

    private static void writeError(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/problem+json");
        response.getWriter().write("{\"status\":" + status + ",\"detail\":\"" + message + "\"}");
    }

    private static class BrowserCsrfHandler implements CsrfTokenRequestHandler {
        private final CsrfTokenRequestHandler masked = new XorCsrfTokenRequestAttributeHandler();
        private final CsrfTokenRequestHandler plain = new CsrfTokenRequestAttributeHandler();

        @Override
        public void handle(HttpServletRequest request, HttpServletResponse response,
                           java.util.function.Supplier<CsrfToken> token) {
            masked.handle(request, response, token);
            if (request.getRequestURI().substring(request.getContextPath().length()).startsWith("/swagger-ui/")) token.get();
        }

        @Override
        public String resolveCsrfTokenValue(HttpServletRequest request, CsrfToken token) {
            String header = request.getHeader(token.getHeaderName());
            return header != null && header.matches("[0-9a-f-]{36}")
                    ? plain.resolveCsrfTokenValue(request, token) : masked.resolveCsrfTokenValue(request, token);
        }
    }

    private static class ActiveAccountFilter extends OncePerRequestFilter {
        private final AccountRepository users;

        ActiveAccountFilter(AccountRepository users) { this.users = users; }

        @Override
        protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
                throws ServletException, IOException {
            var auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)
                    && users.findByEmail(auth.getName()).filter(account -> account.enabled).isEmpty()) {
                new SecurityContextLogoutHandler().logout(request, response, auth);
                if (request.getRequestURI().substring(request.getContextPath().length()).startsWith("/api/")) writeError(response, 401, "Account unavailable.");
                else response.sendRedirect(request.getContextPath() + "/login?disabled");
                return;
            }
            chain.doFilter(request, response);
        }
    }
}
