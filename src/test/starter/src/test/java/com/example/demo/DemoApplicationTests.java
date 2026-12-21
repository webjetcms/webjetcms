package com.example.demo;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.util.TestPropertyValues;
import org.springframework.web.context.support.GenericWebApplicationContext;

import com.webjetcms.boot.WebjetStarterInitializer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class DemoApplicationTests {

    @Value("${local.server.port}")
    private int port;

    private HttpResponse<String> get(String path) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).build();
        return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void firstLaunchDoesNotExposeSetupOrAdmin() throws Exception {
        var response = get("/");
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("WebJET CMS", "WEBJET_SETUP_ENABLED");
        assertThat(get("/wjerrorpages/setup/setup").statusCode()).isEqualTo(403);
        assertThat(get("/admin/").statusCode()).isEqualTo(403);
    }

    @Test
    void starterResolvesAllClassifiersAndOnePersistenceDescriptor() throws Exception {
        var loader = getClass().getClassLoader();
        assertThat(loader.getResource("sk/iway/iwcm/InitServlet.class")).isNotNull();
        assertThat(loader.getResource("META-INF/resources/WEB-INF/sql/blank_web.sql")).isNotNull();
        assertThat(loader.getResource("META-INF/resources/components/menu/menu_ul_li.jsp")).isNotNull();
        assertThat(loader.getResource("net/sourceforge/stripes/controller/StripesFilter.class")).isNotNull();
        assertThat(loader.getResource("org/zefer/pd4ml/PD4ML.class")).isNull();
        assertThat(Collections.list(loader.getResources("META-INF/persistence-webjet.xml"))).hasSize(1);
    }

    @Test
    void installerRequiresExplicitToken() {
        try (var context = new GenericWebApplicationContext()) {
            TestPropertyValues.of("webjet.setup.enabled=true").applyTo(context);
            assertThatThrownBy(() -> new WebjetStarterInitializer().initialize(context))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("webjet.setup.token");
        }
    }

    @Test
    void explicitSetupUsesItsOwnRootAndPreservesCustomerTemplate(@TempDir Path root) throws Exception {
        var template = root.resolve("templates/tmp_generic.jsp");
        Files.createDirectories(template.getParent());
        Files.writeString(template, "custom template");
        try (var context = new SpringApplicationBuilder(DemoApplication.class)
                .properties("server.port=0", "webjet.setup.enabled=true", "webjet.setup.token=" + UUID.randomUUID(),
                    "webjet.starter.document-root=" + root)
                .run()) {
            var environment = context.getEnvironment();
            assertThat(environment.getProperty("webjet.bootstrap.mode")).isEqualTo("setup");
            assertThat(environment.getProperty("server.address")).isEqualTo("127.0.0.1");
            assertThat(root.resolve("WEB-INF/classes")).isDirectory();
            assertThat(root.resolve("WEB-INF/classes/poolman.xml")).doesNotExist();
            assertThat(Files.readString(template)).isEqualTo("custom template");
        }
    }

    @Test
    void retainsCustomExclusionsAndServerBinding() {
        try (var context = new GenericWebApplicationContext()) {
            TestPropertyValues.of("spring.autoconfigure.exclude=example.Custom", "server.address=localhost")
                .applyTo(context);
            new WebjetStarterInitializer().initialize(context);
            assertThat(context.getEnvironment().getProperty("spring.autoconfigure.exclude"))
                .contains("example.Custom", "SecurityAutoConfiguration", "DataJpaRepositoriesAutoConfiguration");
            assertThat(context.getEnvironment().getProperty("server.address")).isEqualTo("localhost");
        }
    }

    @Test
    void missingProductionConfigurationFailsClosed() {
        try (var context = new GenericWebApplicationContext()) {
            TestPropertyValues.of("webjet.starter.require-database=true").applyTo(context);
            assertThatThrownBy(() -> new WebjetStarterInitializer().initialize(context))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("webjetDbname");
        }
    }

    @Test
    void disabledStarterLeavesApplicationSettingsAlone() {
        try (var context = new GenericWebApplicationContext()) {
            TestPropertyValues.of("webjet.starter.enabled=false", "spring.autoconfigure.exclude=example.Custom")
                .applyTo(context);
            new WebjetStarterInitializer().initialize(context);
            assertThat(context.getEnvironment().getProperty("spring.autoconfigure.exclude")).isEqualTo("example.Custom");
            assertThat(context.getEnvironment().containsProperty("webjet.starter.welcome")).isFalse();
        }
    }
}
