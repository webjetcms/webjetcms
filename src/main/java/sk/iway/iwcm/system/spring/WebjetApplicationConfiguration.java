package sk.iway.iwcm.system.spring;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/** Shared application graph for the standalone launcher and the Spring Boot starter. */
@Configuration(proxyBeanMethods = false)
@Import({
    SpringAppInitializer.class,
    WebjetEmbeddedTomcatConfiguration.class,
    SetupApplicationConfiguration.class,
    LicenseRecoveryApplicationConfiguration.class,
    ProductionApplicationConfiguration.class,
    SpringBootStarter.ProductionServletInfrastructureConfiguration.class,
    SpringBootStarter.ProductionServletConfiguration.class
})
public class WebjetApplicationConfiguration {
}
