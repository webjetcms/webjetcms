package com.webjetcms.boot;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Map;

import jakarta.servlet.http.HttpServletResponse;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnNotWarDeployment;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.HttpRequestHandler;
import org.springframework.web.servlet.handler.SimpleUrlHandlerMapping;

import sk.iway.iwcm.system.spring.WebjetApplicationConfiguration;
import sk.iway.iwcm.system.spring.WebjetBootstrapMode;
import sk.iway.iwcm.system.spring.WebjetSetupProperties;

/** Enable WebJET in a servlet application that owns its own main class. */
@AutoConfiguration(beforeName = {
    "org.springframework.boot.webmvc.autoconfigure.WebMvcAutoConfiguration",
    "org.springframework.boot.autoconfigure.context.MessageSourceAutoConfiguration",
    "org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration",
    "org.springframework.boot.security.autoconfigure.web.servlet.ServletWebSecurityAutoConfiguration"
})
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnBooleanProperty(name = WebjetStarterInitializer.ENABLED, matchIfMissing = true)
public class WebjetAutoConfiguration {

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnBooleanProperty(name = WebjetStarterInitializer.WELCOME, havingValue = false)
    @Import(WebjetApplicationConfiguration.class)
    static class Cms {
        @Bean
        @ConditionalOnNotWarDeployment
        WebServerFactoryCustomizer<TomcatServletWebServerFactory> webjetDocumentRoot(
                ConfigurableEnvironment environment) throws IOException {
            Path root = WebjetStarterInitializer.documentRoot(environment);
            if (!environment.containsProperty(WebjetStarterInitializer.DOCUMENT_ROOT) && Files.notExists(root)) {
                Files.createDirectories(root);
                // Setup will store the database credentials under WEB-INF/classes.
                Files.writeString(root.resolve(".gitignore"), "*\n", StandardOpenOption.CREATE_NEW);
            }
            Files.createDirectories(root.resolve("WEB-INF/classes"));
            // The blank installation references this template. Never replace a customer template.
            Path template = root.resolve("templates/tmp_generic.jsp");
            if (WebjetSetupProperties.isEnabled(environment) && Files.notExists(template)) {
                Files.createDirectories(template.getParent());
                try (var source = new ClassPathResource("META-INF/webjet/tmp_generic.jsp").getInputStream()) {
                    Files.copy(source, template);
                }
            }
            return factory -> factory.setDocumentRoot(root.toFile());
        }

        @Bean
        @ConditionalOnProperty(name = WebjetBootstrapMode.PROPERTY_NAME, havingValue = WebjetBootstrapMode.PRODUCTION_VALUE)
        SimpleUrlHandlerMapping webjetHomePage() {
            // PathFilter resolves published pages before falling through to Spring MVC.
            HttpRequestHandler admin = (request, response) -> {
                if (!"GET".equals(request.getMethod()) && !"HEAD".equals(request.getMethod())) {
                    response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
                    return;
                }
                response.sendRedirect(request.getContextPath() + "/admin/");
            };
            return new SimpleUrlHandlerMapping(Map.of("/", admin), 1);
        }
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnBooleanProperty(name = WebjetStarterInitializer.WELCOME)
    @EnableWebSecurity
    static class Welcome {
        @Bean
        @ConditionalOnMissingBean(SecurityFilterChain.class)
        SecurityFilterChain webjetWelcomeSecurity(HttpSecurity http) throws Exception {
            return http.authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.GET, "/").permitAll()
                .anyRequest().denyAll()).build();
        }

        @Bean
        SimpleUrlHandlerMapping webjetWelcomePage() {
            HttpRequestHandler welcome = (request, response) -> {
                if (!"GET".equals(request.getMethod())) {
                    response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
                    return;
                }
                response.setContentType("text/html;charset=UTF-8");
                try (var page = new ClassPathResource("META-INF/webjet-welcome.html").getInputStream()) {
                    page.transferTo(response.getOutputStream());
                }
            };
            // Explicit application controller mappings take precedence.
            return new SimpleUrlHandlerMapping(Map.of("/", welcome), 1);
        }
    }
}
