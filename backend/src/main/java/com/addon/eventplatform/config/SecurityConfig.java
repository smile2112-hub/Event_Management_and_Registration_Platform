package com.addon.eventplatform.config;

import com.addon.eventplatform.organization.OrganizationUserDetailsService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.http.HttpStatus;

/**
 * Configures session authentication, CSRF, and the public API routes.
 * Changing the route list can expose protected organization data, so keep it aligned with controller access.
 */
@Configuration
public class SecurityConfig extends WebSecurityConfigurerAdapter {
    private final OrganizationUserDetailsService userDetailsService;

    public SecurityConfig(OrganizationUserDetailsService userDetailsService) {
        this.userDetailsService = userDetailsService;
    }

    /** Connects organization lookups to Spring Security's credential verification. */
    @Override
    protected void configure(AuthenticationManagerBuilder auth) throws Exception {
        auth.userDetailsService(userDetailsService).passwordEncoder(passwordEncoder());
    }

    /**
     * Requires authentication by default and permits only sign-in, health, and public-event routes.
     * CSRF remains enabled for all state-changing requests, including registration.
     */
    @Override
    protected void configure(HttpSecurity http) throws Exception {
        http
            .cors()
            .and()
            .csrf()
                .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
            .and()
            .authorizeRequests()
                .antMatchers("/api/auth/csrf", "/api/auth/register", "/api/auth/login",
                    "/api/public/**", "/h2-console/**", "/actuator/health/**").permitAll()
                .anyRequest().authenticated()
            .and()
            .exceptionHandling()
                .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED))
            .and()
            .headers().frameOptions().sameOrigin();
    }

    /** Exposes the configured manager so the auth controller can authenticate login requests. */
    @Bean
    @Override
    public AuthenticationManager authenticationManagerBean() throws Exception {
        return super.authenticationManagerBean();
    }

    /** Supplies the password encoder used for both account creation and login verification. */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
