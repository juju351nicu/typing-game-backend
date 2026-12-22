package jp.clip.typinggame.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.head;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("JAR同梱のVue配信")
class BundledFrontendTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("画面とアセットを認証なしで配信し、登録済みの直リンクをVueへ渡す")
    void servesPublicFrontendAndForwardsKnownRoutes() throws Exception {
        mockMvc.perform(get("/")).andExpect(status().isOk()).andExpect(forwardedUrl("index.html"));
        mockMvc.perform(get("/guide/bundled-frontend"))
                .andExpect(status().isOk()).andExpect(forwardedUrl("/index.html"));
        mockMvc.perform(head("/scoresBoard/"))
                .andExpect(status().isOk()).andExpect(forwardedUrl("/index.html"));
        mockMvc.perform(get("/assets/bundled-frontend-test.js")).andExpect(status().isOk());
        mockMvc.perform(get("/assets/missing.js")).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("画面の公開範囲を広げてもAPIと書き込みの認可を維持する")
    void preservesApiAuthorization() throws Exception {
        mockMvc.perform(get("/api/rankings/page"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items").isArray());
        mockMvc.perform(get("/api/me/scores"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.fieldErrors[0].errorCode").value("UNAUTHORIZED"));
        mockMvc.perform(get("/api/admin/notifications")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/scoresBoard")).andExpect(status().isUnauthorized());
    }
}
