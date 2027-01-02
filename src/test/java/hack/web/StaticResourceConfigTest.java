package hack.web;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * RUHR-WSH-43: the service worker must be revalidated on every request so a
 * changed worker reaches players (and is not pinned by Cloudflare's default
 * caching of .js files).
 */
@WebMvcTest(HackController.class)
@Import(StaticResourceConfig.class)
@DisplayName("Static resource cache headers")
class StaticResourceConfigTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private HighScoreService highScoreService;

    @MockBean
    private GameSession session;

    @Test
    @DisplayName("/sw.js is served with Cache-Control: no-cache")
    void swJsIsNoCache() throws Exception {
        mockMvc.perform(get("/sw.js"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-cache"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("CACHE_NAME")));
    }

    @Test
    @DisplayName("other static files are left alone")
    void otherStaticFilesUnchanged() throws Exception {
        mockMvc.perform(get("/manifest.json"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("Cache-Control"));
    }
}
