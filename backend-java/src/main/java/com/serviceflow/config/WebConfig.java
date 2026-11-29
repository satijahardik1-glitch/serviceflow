package com.serviceflow.config;

import java.nio.file.Path;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Serves the built React app (frontend/dist) with SPA fallback.
 * Unknown non-API paths return index.html so React Router can handle client-side navigation.
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    private static final Logger log = LoggerFactory.getLogger(WebConfig.class);

    private final AppProperties props;

    public WebConfig(AppProperties props) {
        this.props = props;
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        Path dist = Path.of(props.frontendDist()).toAbsolutePath().normalize();
        // Use file:/// URI with properly encoded path
        String distUri = dist.toUri().toString();
        if (!distUri.endsWith("/")) distUri += "/";

        log.info("Frontend dist path: {}", dist);
        log.info("Frontend dist URI:  {}", distUri);
        log.info("index.html exists:  {}", dist.resolve("index.html").toFile().exists());

        // Assets: long-lived cache (content-hashed filenames)
        registry.addResourceHandler("/assets/**")
                .addResourceLocations(distUri + "assets/", "classpath:/static/assets/")
                .setCacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable());

        // SPA catch-all: serve static files or fall back to index.html
        // We use a SpaResourceResolver that directly uses FileSystemResource to avoid
        // Spring's URL-encoded path security check issues with spaces in directory names.
        registry.addResourceHandler("/**")
                .addResourceLocations(distUri, "classpath:/static/")
                .setCacheControl(CacheControl.noCache())
                .resourceChain(true)
                .addResolver(new SpaResourceResolver(dist));
    }
}
