package com.jardinahora.backend.config;

import com.jardinahora.backend.services.oauth2.security.CustomOAuth2UserDetailService;
import com.jardinahora.backend.services.oauth2.security.handler.CustomOAuth2FailureHandler;
import com.jardinahora.backend.services.oauth2.security.handler.CustomOAuth2SuccessHandler;
import com.jardinahora.backend.services.security.UserDetailsServiceCustom;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.boot.web.servlet.ServletListenerRegistrationBean;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.session.HttpSessionEventPublisher;
import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configuration.WebSecurityCustomizer;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Arrays;
import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Autowired
    private CustomOAuth2UserDetailService customOAuth2UserDetailService;

    @Autowired
    private CustomOAuth2FailureHandler customOAuth2FailureHandler;

    @Autowired
    private CustomOAuth2SuccessHandler customOAuth2SuccessHandler;

    @Autowired
    private UserDetailsServiceCustom userDetailsServiceCustom;

    @Bean
    public BCryptPasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Value("${frontend.url}")
    private String frontendUrl;

    /*@Autowired
    private OAuth2LoginSuccessHandler oAuth2LoginSuccessHandler;

    @Value("${frontend.url}")
    private String frontendUrl;*/

    /*@Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .authorizeHttpRequests(auth -> {
                    auth.anyRequest().authenticated();
                })
                .oauth2Login(oauth2 -> {
                    oauth2.loginPage("/oauth2-google").permitAll();
                    oauth2.loginPage("/oauth2-github").permitAll();
                    oauth2.successHandler(oAuth2LoginSuccessHandler);
                })
                .build();
    }*/

    /** Quem está dentro: é o que permite encerrar a sessão de quem perdeu um acesso. */
    @Bean
    public SessionRegistry sessionRegistry() {
        return new SessionRegistryImpl();
    }

    @Bean
    public static ServletListenerRegistrationBean<HttpSessionEventPublisher> httpSessionEventPublisher() {
        return new ServletListenerRegistrationBean<>(new HttpSessionEventPublisher());
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, LoginAttempts attempts) throws Exception {

        AuthenticationManagerBuilder builder = http.getSharedObject(AuthenticationManagerBuilder.class);

        builder.userDetailsService(userDetailsServiceCustom).passwordEncoder(passwordEncoder());

        AuthenticationManager manager = builder.build();

        // O painel lê o cookie XSRF-TOKEN e devolve o valor no cabeçalho X-XSRF-TOKEN.
        CookieCsrfTokenRepository csrfTokens = CookieCsrfTokenRepository.withHttpOnlyFalse();
        csrfTokens.setCookiePath("/");
        CsrfTokenRequestAttributeHandler csrfHandler = new CsrfTokenRequestAttributeHandler();
        csrfHandler.setCsrfRequestAttributeName(null); // envia o cookie já na primeira resposta

        http
                .csrf(csrf -> csrf.csrfTokenRepository(csrfTokens).csrfTokenRequestHandler(csrfHandler)
                        // O ESP32 usa chave própria; o login por senha é um formulário enviado antes da sessão.
                        .ignoringRequestMatchers("/api/embedded-system/data", "/sign-in"))
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
//                .csrf(AbstractHttpConfigurer::disable)
//                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .authorizeHttpRequests(customizer -> customizer
                        .requestMatchers("/home/auth").permitAll()
                        .requestMatchers(HttpMethod.GET, "/position").permitAll()
                        // Só o que muda nos horários, sem o motivo. A lista completa pede login.
                        .requestMatchers(HttpMethod.GET, "/special-occurrence/public").permitAll()
                        // O sistema embarcado (ESP32) não faz login: o controller confere a chave X-Device-Key
                        .requestMatchers("/api/embedded-system/data").permitAll()
                        // Endpoints públicos para confirmação de e-mail
                        .requestMatchers("/user/confirm-email").permitAll()
                        .requestMatchers("/user/resend-confirmation").permitAll()
                        .requestMatchers("/admin/**").hasAuthority("ADMIN")
                        .requestMatchers("/api/notifications/**").hasAnyAuthority("USER", "ADMIN")
                        .requestMatchers("/api/realtime/**").hasAnyAuthority("USER", "ADMIN")
                        .requestMatchers("/user/**").hasAnyAuthority("USER", "ADMIN")
                        .requestMatchers("/actuator/health", "/actuator/info").permitAll()
                        .requestMatchers("/actuator/**").hasAuthority("ADMIN")
                        .anyRequest().authenticated()
                )
                .formLogin( form -> {
//                    form.loginPage("/login");
                    form.loginPage(frontendUrl+"/login");
                    form.loginProcessingUrl("/sign-in");
                    form.successHandler((request, response, authentication) -> {
                        attempts.succeeded(request.getParameter("username"), request.getRemoteAddr());
                        response.sendRedirect(frontendUrl + "/home");
                    });
                    form.failureHandler((request, response, failure) -> {
                        // Falha interna, como banco fora do ar, não é senha errada.
                        if (!(failure instanceof AuthenticationServiceException)) {
                            attempts.failed(request.getParameter("username"), request.getRemoteAddr());
                        }
                        response.sendRedirect(frontendUrl + "/login?error");
                    });
                    form.permitAll();
                })
                .logout(logout -> {
                    logout.invalidateHttpSession(true);
                    logout.deleteCookies("JSESSIONID");
//                    logout.deleteCookies("JSESSIONID", "XSRF-TOKEN");
                    logout.clearAuthentication(true);
                    logout.logoutRequestMatcher(new AntPathRequestMatcher("/logout"));
//                    logout.logoutRequestMatcher(new AntPathRequestMatcher(frontendUrl+"/logout"));
//                    logout.logoutSuccessUrl("/login?logout");
                    logout.logoutSuccessUrl(frontendUrl+"/login?logout");
                })
                .addFilterBefore(new LoginAttemptsFilter(attempts, frontendUrl + "/login"), UsernamePasswordAuthenticationFilter.class)
                .exceptionHandling( exception -> {
                    exception.accessDeniedHandler((request, response, denied) -> response.setStatus(403));
                })
                .authenticationManager(manager)
                .oauth2Login(oauth2 -> {
//                    oauth2.loginPage("/login");
                    oauth2.loginPage(frontendUrl+"/login");
//                    oauth2.defaultSuccessUrl("/home/index",true);
                    oauth2.defaultSuccessUrl(frontendUrl+"/home",true);
                    oauth2.userInfoEndpoint(user -> {
                        user.userService(customOAuth2UserDetailService);
                    });
                    oauth2.successHandler(customOAuth2SuccessHandler);
                    oauth2.failureHandler(customOAuth2FailureHandler);
                })
                .sessionManagement(session -> {
                    session.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED);
                    // Sem limite de aparelhos por pessoa. A sessão encerrada responde 401, e o painel pede para entrar.
                    session.maximumSessions(-1).sessionRegistry(sessionRegistry())
                            .expiredSessionStrategy(event -> event.getResponse().setStatus(401));
                })
        ;

        return http.build();

    }

    /*@Bean
    CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(List.of(frontendUrl));
        configuration.addAllowedHeader("*");
        configuration.addAllowedMethod("*");
        configuration.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource urlBasedCorsConfigurationSource = new UrlBasedCorsConfigurationSource();
        urlBasedCorsConfigurationSource.registerCorsConfiguration("/**", configuration);
        return urlBasedCorsConfigurationSource;
    }*/

    @Bean
    CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(List.of(frontendUrl));
        // Permite métodos necessários para o sistema embarcado e frontend
        configuration.setAllowedMethods(Arrays.asList("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        configuration.setAllowCredentials(true);
        configuration.setAllowedHeaders(Arrays.asList("Authorization", "Cache-Control", "Content-Type", "X-Requested-With", "X-XSRF-TOKEN"));
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    @Bean
    public WebSecurityCustomizer webSecurityCustomizer(){
        return (web) ->
                web.ignoring()
                        .requestMatchers("/js/**", "/css/**");
    }

}