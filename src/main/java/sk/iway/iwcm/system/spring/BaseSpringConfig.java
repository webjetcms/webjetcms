package sk.iway.iwcm.system.spring;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.web.config.PageableHandlerMethodArgumentResolverCustomizer;
import org.springframework.format.FormatterRegistry;
import org.springframework.http.MediaType;
import org.springframework.http.converter.AbstractJacksonHttpMessageConverter;
import org.springframework.http.converter.HttpMessageConverters;
import org.springframework.http.converter.ResourceHttpMessageConverter;
import org.springframework.http.converter.StringHttpMessageConverter;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.web.servlet.HandlerExceptionResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.view.freemarker.FreeMarkerConfigurer;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.cfg.DateTimeFeature;

import freemarker.core.Configurable;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import sk.iway.iwcm.FreemarkerHelpers;
import sk.iway.iwcm.InitServlet;
import sk.iway.iwcm.Logger;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.rest.PublicRestError;

import org.springframework.boot.web.error.ErrorPage;
import org.springframework.boot.web.error.ErrorPageRegistrar;
import org.springframework.http.HttpStatus;

@Configuration
@EnableAsync
@ComponentScan({
    "sk.iway.iwcm.system.spring.components"
})
@SuppressWarnings({"java:S6813"})
public class BaseSpringConfig implements WebMvcConfigurer, ConfigurableSecurity
{
    //we need to have autowired like this because we need to use it in the SpringSecurityConf.configureSecurity method, and we cannot autowire it there directly
    @Autowired
    ApplicationContext applicationContext;

    private static final Charset UTF8 = StandardCharsets.UTF_8;

//    @Value("${springfox.documentation.swagger.v2.path}")
//    private String swagger2Endpoint;
    @Override
    public void configureSecurity(HttpSecurity http) throws Exception
    {
        Logger.println(BaseSpringConfig.class, "-------> Configure security, http="+http);
        SpringAppInitializer.dtDiff("Configure security START");

        http
            .authorizeHttpRequests(authz -> authz
                .requestMatchers("/private/rest/**", "/webjars/**").authenticated()
                .requestMatchers("/swagger-ui**", "/swagger-ui/**", "/admin/rest/**").hasRole("Group_admin")
            );

        SpringAppInitializer.dtDiff("Configure security DONE");
    }

    /**
     * OpenAPI info configuration - used by OpenApiRestController
     * @return OpenAPI with WebJET API info
     */
    @Bean
    public OpenAPI apiInfo() {
        Logger.println(BaseSpringConfig.class, "-------> OpenAPI apiInfo()");
        OpenAPI apiInfo = new OpenAPI()
                .info(new Info().title("WebJET CMS API")
                .description("For more info visit <a href='https://docs.webjetcms.sk'>WebJET CMS Documentation</a> or <a href='http://github.com/webjetcms/webjetcms/'>GitHub Repository</a>")
                .version(InitServlet.getActualVersion()));
        return apiInfo;
    }

    /**
     * Nastavenie MAX velkosti stranky pre Spring data (bola to dost fuska...)
     * vid: https://stackoverflow.com/questions/35397912/how-to-configure-pageablehandlermethodargumentresolver-in-spring-boot-application
     * @return
     */
    @Bean
    PageableHandlerMethodArgumentResolverCustomizer webjetSortCustomizer() {
        Logger.println(BaseSpringConfig.class, "-------> sortCustomizer()");
        return p -> p.setMaxPageSize(Integer.MAX_VALUE);
    }

    @Override
    public void configureMessageConverters(HttpMessageConverters.ServerBuilder builder) {
        Logger.println(BaseSpringConfig.class, "-------> configureMessageConverters(builder)");

        builder.registerDefaults();
        builder.configureMessageConverters(converter -> {
            if (converter instanceof AbstractJacksonHttpMessageConverter<?> jacksonConverter) {
                configureJackson3(jacksonConverter);
            }
        });

        StringHttpMessageConverter stringConverter = new StringHttpMessageConverter();
        List<MediaType> mediaTypes = new ArrayList<>();
        mediaTypes.add(new MediaType("text", "plain", UTF8));
        mediaTypes.add(new MediaType("text", "html", UTF8));
        mediaTypes.add(new MediaType("application", "json", UTF8));
        stringConverter.setSupportedMediaTypes(mediaTypes);
        builder.withStringConverter(stringConverter);

        //aby isla tlac do PDF (application/octet-stream)
        builder.addCustomConverter(new ResourceHttpMessageConverter(true));
    }

    @SuppressWarnings("unchecked")
    private <T extends ObjectMapper> void configureJackson3(AbstractJacksonHttpMessageConverter<T> jacksonConverter) {
        //set for jackson 2 compatibility
        //https://spring.io/blog/2025/10/07/introducing-jackson-3-support-in-spring
        T mapper = (T) jacksonConverter.getMapper().rebuild()
                .enable(DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS)
                .disable(DateTimeFeature.WRITE_DATE_TIMESTAMPS_AS_NANOSECONDS)
                .disable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
                .build();

        jacksonConverter.registerMappersForType(Object.class, registrations -> {
            for (MediaType mediaType : jacksonConverter.getSupportedMediaTypes()) {
                registrations.put(mediaType, mapper);
            }
        });
    }

    @Override
    public void extendHandlerExceptionResolvers(List<HandlerExceptionResolver> resolvers) {
        resolvers.add(0, (request, response, handler, exception) -> {
            if (PublicRestError.isPublicRequest(request)) {
                PublicRestError.recordException(request, exception);
            }
            return null; // Let the existing resolver select the HTTP status and protocol headers.
        });
    }

    @Override
    public void addFormatters(FormatterRegistry registry) {
        Logger.println(BaseSpringConfig.class, "-------> addFormatters()");
        //super.addFormatters(registry);
        registry.addConverter(new DateConverter());
        registry.addConverter(new LongDateTimeConverter());
    }

    @Bean
    public FreeMarkerConfigurer freemarkerConfig(HttpServletRequest request) {
        Logger.println(BaseSpringConfig.class, "-------> 1 freemarkerConfig()");

        FreeMarkerConfigurer freeMarkerConfigurer = new FreeMarkerConfigurer();
        Map<String, Object> map = new HashMap<>();
        map.put("request", request);
        // z nejakeho dovodu robi problem pri inicializacii webjetu
//        map.put("currentUser", UsersDB.getCurrentUser(session));
        map.put("Tools", new Tools());
        map.put("WebjetHelpers", new FreemarkerHelpers(request));
        freeMarkerConfigurer.setFreemarkerVariables(map);
        freeMarkerConfigurer.setDefaultEncoding("windows-1250");


        Properties settings = new Properties();
        settings.put("auto_import", "spring.ftl as spring");
        settings.put(Configurable.NUMBER_FORMAT_KEY, "computer"); // vypisanie cisiel bez medzier
//        settings.put("template_exception_handler", getFreemarkerExceptionHandler());
//        settings.put("url_escaping_charset", WebConstants.CHAR_SET_UTF_8);
        freeMarkerConfigurer.setFreemarkerSettings(settings);

        // treba prazdny string, inac neresolvuje freemarker views
        freeMarkerConfigurer.setTemplateLoaderPath("");

        SpringAppInitializer.dtDiff("freemarkerConfig DONE");
        return freeMarkerConfigurer;
    }

    /**
     * jeeff: toto potrebujeme ako default handler na staticke subory, v SpringAppInitializer sa bindne Spring dispatcher na / a on nehandluje css, html atd
     * https://stackoverflow.com/questions/29394493/spring-mvc-configuration-enable
     */
    /*@Override
    public void configureDefaultServletHandling(DefaultServletHandlerConfigurer configurer) {
        Logger.println(BaseSpringConfig.class, "-------> configureDefaultServletHandling()");
        configurer.enable();
        SpringAppInitializer.dtDiff("configureDefaultServletHandling DONE");
    }*/

    /*@Override
    public void configurePathMatch(PathMatchConfigurer configurer) {
        configurer.setUseTrailingSlashMatch(true); // Povolí zlučovanie trailing slash
    }*/

    /**
     * Register JSP error pages for common HTTP error codes.
     * Spring Boot's BasicErrorController remains available as a fallback for
     * status codes that are not registered here.
     * Error responses for the registered status codes dispatch directly to the JSP files.
     * Mirrors the web.xml &lt;error-page&gt; entries used in the external Tomcat deployment.
     */
    @Bean
    public ErrorPageRegistrar errorPageRegistrar() {
        return registry -> {
            Logger.println(BaseSpringConfig.class, "-------> Registering JSP error pages");
            registry.addErrorPages(
                new ErrorPage(HttpStatus.BAD_REQUEST, "/403.jsp"),
                new ErrorPage(HttpStatus.UNAUTHORIZED, "/403.jsp"),
                new ErrorPage(HttpStatus.FORBIDDEN, "/403.jsp"),
                new ErrorPage(HttpStatus.NOT_FOUND, "/404.jsp"),
                new ErrorPage(HttpStatus.METHOD_NOT_ALLOWED, "/403.jsp"),
                new ErrorPage(HttpStatus.INTERNAL_SERVER_ERROR, "/500.jsp")
            );
        };
    }
}
