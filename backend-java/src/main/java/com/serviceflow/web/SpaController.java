package com.serviceflow.web;

import com.serviceflow.config.AppProperties;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;

/**
 * Fallback controller: serves index.html for all non-API, non-asset SPA routes.
 * This runs AFTER Spring's resource handler (which serves /assets/**).
 * API requests are handled by @RestController mappings; this catches everything else.
 *
 * Uses request forwarding from WebConfig's error handler / filter instead.
 */
@Controller
public class SpaController {

    private static final Logger log = LoggerFactory.getLogger(SpaController.class);

    private final byte[] indexHtml;

    public SpaController(AppProperties props) throws IOException {
        Path dist = Path.of(props.frontendDist()).toAbsolutePath().normalize();
        Path indexPath = dist.resolve("index.html");
        log.info("SpaController: index.html at {}", indexPath);
        this.indexHtml = Files.readAllBytes(indexPath);
        log.info("SpaController: loaded {} bytes", indexHtml.length);
    }

    /**
     * Catch-all SPA fallback. Spring MVC evaluates @RequestMapping handlers before
     * static resource handlers, so this only triggers for non-API, non-asset paths
     * that don't match any other @RestController mapping.
     *
     * We explicitly map known SPA routes to avoid conflicts with API endpoints.
     */
    @GetMapping(
        value = {"", "/", "/login", "/register"},
        produces = MediaType.TEXT_HTML_VALUE
    )
    @ResponseBody
    public ResponseEntity<byte[]> indexPage() {
        log.debug("Serving index.html from SpaController");
        return ResponseEntity.ok()
                .contentType(MediaType.TEXT_HTML)
                .body(indexHtml);
    }
}
