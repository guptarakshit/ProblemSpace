package com.problemspace.auth;

import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.CsrfConfigurer;
import org.springframework.security.config.annotation.web.configurers.RequestCacheConfigurer;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationEntryPointFailureHandler;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;

@Configuration
public class SecurityConfig {

    /** Every request passes through these filters before it reaches a controller. */
    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        var unauthorized = new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED);

        http
                // The first matching rule wins. Anything not listed needs a login,
                // so an endpoint someone forgets to list is closed, not open.
                .authorizeHttpRequests(rules -> rules
                        // Lets Spring show its own error response, such as a 403, to someone logged out.
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/categories").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/signup").permitAll()
                        .requestMatchers("/api/moderation/**").hasRole("MODERATOR")
                        .anyRequest().authenticated())

                // Spring handles POST /api/auth/login itself: there is no controller for it.
                .formLogin(login -> login
                        .loginProcessingUrl("/api/auth/login")
                        .usernameParameter("email")
                        .successHandler((request, response, user) ->
                                response.setStatus(HttpStatus.NO_CONTENT.value()))
                        // The same answer for a wrong email, a wrong password and a disabled account.
                        .failureHandler(new AuthenticationEntryPointFailureHandler(unauthorized)))

                .logout(logout -> logout
                        .logoutUrl("/api/auth/logout")
                        .logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT)))

                // Sends the CSRF token in a cookie that our JavaScript copies into a header.
                .csrf(CsrfConfigurer::spa)

                // An API answers 401. The default would redirect to an HTML login page and
                // remember where to go back to, which creates a session for every visitor.
                .exceptionHandling(errors -> errors.authenticationEntryPoint(unauthorized))
                .requestCache(RequestCacheConfigurer::disable);

        return http.build();
    }

    /** bcrypt is slow on purpose, and salts each hash, so a leaked table is expensive to crack. */
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
