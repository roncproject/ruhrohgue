package hack.web;

import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Cache headers for the service worker script (RUHR-WSH-43).
 *
 * <p>Without a {@code Cache-Control} header, {@code sw.js} was served with only
 * a {@code Last-Modified} date, and Cloudflare caches {@code .js} files by
 * default. A changed worker (for example a bumped cache name) could then reach
 * players late. {@code no-cache} makes browsers and caches revalidate with the
 * server on every request; an unchanged file still answers {@code 304}, so it
 * costs almost nothing.</p>
 *
 * <p>Only {@code /sw.js} is affected; every other static file keeps Spring's
 * default handling.</p>
 */
@Configuration
public class StaticResourceConfig implements WebMvcConfigurer {

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/sw.js")
                .addResourceLocations("classpath:/static/")
                .setCacheControl(CacheControl.noCache());
    }
}
