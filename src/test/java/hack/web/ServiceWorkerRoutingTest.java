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
}
