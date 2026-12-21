package sk.iway.iwcm.setup;

import java.util.UUID;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

import sk.iway.iwcm.system.spring.WebjetSetupProperties;

/** Separate login for installation before the WebJET user database is available. */
@Configuration(proxyBeanMethods = false)
@EnableWebSecurity
public class SetupSecurityConfiguration {

    @Bean
    PasswordEncoder setupPasswordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    UserDetailsService setupUserDetailsService(Environment environment, PasswordEncoder setupPasswordEncoder) {
        String token = WebjetSetupProperties.requireToken(environment);
        return new InMemoryUserDetailsManager(User.withUsername("setup")
            .password(setupPasswordEncoder.encode(token))
            .roles("SETUP")
            .build());
    }

    @Bean
    SecurityFilterChain setupSecurityFilterChain(HttpSecurity http) throws Exception {
        // Tomcat can persist sessions. Never restore an installer login on a subsequent startup.
        HttpSessionSecurityContextRepository contexts = new HttpSessionSecurityContextRepository();
        contexts.setSpringSecurityContextKey("WEBJET_SETUP_" + UUID.randomUUID());
        http.securityContext(context -> context.securityContextRepository(contexts));
        // Preserve the selected setup language, but never return the installer to a denied URL.
        String setupUrl = "/wjerrorpages/setup/setup";
        HttpSessionRequestCache requests = new HttpSessionRequestCache();
        requests.setRequestMatcher(PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.GET, setupUrl));
        http.requestCache(cache -> cache.requestCache(requests));
        http.authorizeHttpRequests(authorize -> authorize
            .requestMatchers("/wjerrorpages/setup/**").hasRole("SETUP")
            .anyRequest().denyAll()
        );
        http.formLogin(form -> form
            .defaultSuccessUrl(setupUrl)
            .permitAll()
        );
        http.logout(logout -> logout.permitAll());
        http.sessionManagement(session -> session
            .sessionFixation(sessionFixation -> sessionFixation.migrateSession())
        );
        return http.build();
    }
}
