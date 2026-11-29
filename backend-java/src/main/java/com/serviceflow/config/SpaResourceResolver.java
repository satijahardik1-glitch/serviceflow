package com.serviceflow.config;

import jakarta.servlet.http.HttpServletRequest;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.web.servlet.resource.ResourceResolver;
import org.springframework.web.servlet.resource.ResourceResolverChain;

/**
 * Resolves static assets from the React dist directory, falling back to index.html
 * for all unknown paths (SPA client-side routing support).
 *
 * Uses direct filesystem access to avoid URL-encoding issues with spaces in directory names.
 */
public class SpaResourceResolver implements ResourceResolver {

    private static final Logger log = LoggerFactory.getLogger(SpaResourceResolver.class);

    private final Path distDir;
    private final File indexHtml;

    public SpaResourceResolver(Path distDir) {
        this.distDir = distDir.toAbsolutePath().normalize();
        this.indexHtml = this.distDir.resolve("index.html").toFile();
    }

    @Override
    public Resource resolveResource(HttpServletRequest request, String requestPath,
                                    List<? extends Resource> locations, ResourceResolverChain chain) {
        log.debug("resolveResource: requestPath='{}'", requestPath);

        // API paths must not be served as static files
        if (requestPath.startsWith("api/") || requestPath.equals("api")) {
            return null;
        }

        // Try to serve a real static file (assets, favicon.ico, manifest, robots.txt, etc.)
        if (!requestPath.isEmpty()) {
            try {
                File candidate = distDir.resolve(requestPath).normalize().toFile();
                // Security: ensure the resolved file is within distDir (prevent path traversal)
                if (candidate.getCanonicalPath().startsWith(distDir.toFile().getCanonicalPath())
                        && candidate.isFile()) {
                    log.debug("Serving static file: {}", candidate.getName());
                    return new FileSystemResource(candidate);
                }
            } catch (IOException e) {
                log.debug("Static file lookup failed for '{}': {}", requestPath, e.getMessage());
            }
        }

        // SPA fallback: serve index.html so React Router can handle the route
        if (indexHtml.exists()) {
            log.debug("SPA fallback -> index.html (requestPath='{}')", requestPath);
            return new FileSystemResource(indexHtml);
        }

        log.warn("index.html not found at: {}", indexHtml.getAbsolutePath());
        return null;
    }

    @Override
    public String resolveUrlPath(String resourcePath, List<? extends Resource> locations,
                                 ResourceResolverChain chain) {
        return chain.resolveUrlPath(resourcePath, locations);
    }
}
