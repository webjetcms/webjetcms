package com.webjetcms.boot;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.data.jpa.autoconfigure.DataJpaRepositoriesAutoConfiguration;
import org.springframework.boot.security.autoconfigure.SecurityAutoConfiguration;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.web.context.ConfigurableWebApplicationContext;

import sk.iway.iwcm.system.spring.WebjetBootstrapApplicationContextInitializer;
import sk.iway.iwcm.system.spring.WebjetSetupProperties;

/** Choose the CMS graph before Boot evaluates its auto-configuration conditions. */
public final class WebjetStarterInitializer
        implements ApplicationContextInitializer<ConfigurableApplicationContext>, Ordered {

    static final String ENABLED = "webjet.starter.enabled";
    static final String WELCOME = "webjet.starter.welcome";
    static final String DOCUMENT_ROOT = "webjet.starter.document-root";
    private static final String CONTEXT_DB = "server.servlet.context-parameters.webjetDbname";
    private static final String EXCLUSIONS = "spring.autoconfigure.exclude";

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 20;
    }

    @Override
    public void initialize(ConfigurableApplicationContext context) {
        ConfigurableEnvironment environment = context.getEnvironment();
        if (!(context instanceof ConfigurableWebApplicationContext web) || context.getParent() != null
                || WebjetBootstrapApplicationContextInitializer.isRegistered(context)
                || !environment.getProperty(ENABLED, Boolean.class, true)) {
            return;
        }

        boolean setup = WebjetSetupProperties.isEnabled(environment);
        Path poolman = documentRoot(environment).resolve("WEB-INF/classes/poolman.xml");
        boolean configured = environment.containsProperty(CONTEXT_DB)
            || environment.containsProperty("webjetDbname") || environment.containsProperty("webjet.dbname")
            || System.getProperty("webjetPoolmanPath") != null || context.getResource("classpath:poolman.xml").exists();
        if (web.getServletContext() != null) {
            configured |= web.getServletContext().getInitParameter("webjetDbname") != null
                || context.getResource("/WEB-INF/classes/poolman.xml").exists();
        } else if (!configured && Files.isRegularFile(poolman)) {
            // DB preflight runs before Tomcat can resolve /WEB-INF/classes/poolman.xml.
            environment.getPropertySources().addLast(new MapPropertySource("webjetPoolman",
                Map.of(CONTEXT_DB, poolman.toString())));
            configured = true;
        }

        // Never start the installer in response to a failed production preflight.
        boolean welcome = !setup && !configured;
        if (welcome && environment.getProperty("webjet.starter.require-database", Boolean.class, false)) {
            throw new IllegalStateException("WebJET requires a database. Set webjetDbname or provide poolman.xml");
        }

        Set<String> exclusions = new LinkedHashSet<>(Binder.get(environment)
            .bind(EXCLUSIONS, Bindable.listOf(String.class)).orElseGet(List::of));
        exclusions.add(DataJpaRepositoriesAutoConfiguration.class.getName());
        exclusions.add(SecurityAutoConfiguration.class.getName());
        exclusions.add("org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration");

        environment.getPropertySources().addFirst(new MapPropertySource("webjetStarter",
            Map.of(WELCOME, welcome, EXCLUSIONS, String.join(",", exclusions))));
        // A newly installed site must stay local after the first restart as well.
        environment.getPropertySources().addLast(new MapPropertySource("webjetLocalServer",
            Map.of("server.address", "127.0.0.1")));
        if (!welcome) {
            environment.getPropertySources().addLast(new MapPropertySource("webjetDefaults", Map.of(
                "spring.thymeleaf.enabled", false,
                "spring.mvc.view.prefix", "/",
                "spring.mvc.view.suffix", ".jsp",
                "server.tomcat.max-part-count", 1000,
                "server.mime-mappings.properties", "text/plain"
            )));
            new WebjetBootstrapApplicationContextInitializer().initialize(context);
        }
    }

    static Path documentRoot(ConfigurableEnvironment environment) {
        return Path.of(environment.getProperty(DOCUMENT_ROOT, ".webjet")).toAbsolutePath().normalize();
    }
}
