package hack.web;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Guards the service worker's routing (RUHR-BUG-26): live data must go
 * network-first, otherwise a browser keeps showing the first response it ever
 * cached. sw.js is plain JavaScript, so this checks its source text.
 */
@DisplayName("sw.js routing")
class ServiceWorkerRoutingTest {

    private static String serviceWorker() throws IOException {
        try (InputStream in = ServiceWorkerRoutingTest.class.getResourceAsStream("/static/sw.js")) {
            assertNotNull(in, "sw.js must be on the classpath under /static");
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    /** The condition that guards the network-first branch. */
    private static String networkFirstCondition(String js) {
        int start = js.indexOf("if (url.pathname === '/api/v1/new'");
        int end = js.indexOf("event.respondWith(networkFirst(req))", start);
        assertTrue(start >= 0 && end > start, "network-first branch not found in sw.js");
        return js.substring(start, end);
    }

    @Test
    @DisplayName("/dev/scores is served network-first, not from the cache")
    void devScoresIsNetworkFirst() throws IOException {
        assertTrue(networkFirstCondition(serviceWorker()).contains("'/dev/scores'"));
    }

    @Test
    @DisplayName("the game API stays network-first")
    void gameApiIsNetworkFirst() throws IOException {
        String condition = networkFirstCondition(serviceWorker());
        assertTrue(condition.contains("'/api/v1/new'"));
        assertTrue(condition.contains("'/api/v1/command'"));
        assertTrue(condition.contains("'/api/v1/state'"));
    }

    @Test
    @DisplayName("the app shell is pre-cached so it starts offline (RUHR-WSH-47)")
    void shellIsPrecached() throws IOException {
        String js = serviceWorker();
        String assets = js.substring(js.indexOf("STATIC_ASSETS"), js.indexOf("];", js.indexOf("STATIC_ASSETS")));
        for (String path : new String[] {"'/'", "'/css/hack.css'", "'/js/hack.js'", "'/manifest.json'"}) {
            assertTrue(assets.contains(path), path + " must be pre-cached");
        }
    }

    @Test
    @DisplayName("the offline fallback is a page that exists, not /index.html")
    void offlineFallbackIsTheShell() throws IOException {
        String js = serviceWorker();
        assertTrue(!js.contains("match('/index.html')"), "/index.html is not a route of this app");
        assertTrue(js.contains("caches.match('/')"));
    }

    @Test
    @DisplayName("every icon the manifest names exists, and none is 'any maskable'")
    void manifestIconsExist() throws IOException {
        String manifest;
        try (InputStream in = ServiceWorkerRoutingTest.class.getResourceAsStream("/static/manifest.json")) {
            assertNotNull(in, "manifest.json must be on the classpath under /static");
            manifest = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        assertTrue(!manifest.contains("any maskable"), "split the icon purposes");
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"src\":\\s*\"(/icons/[^\"]+)\"").matcher(manifest);
        int found = 0;
        while (m.find()) {
            found++;
            assertNotNull(ServiceWorkerRoutingTest.class.getResource("/static" + m.group(1)), m.group(1) + " is missing");
        }
        assertTrue(found >= 4, "expected at least four icon entries");
    }
}
