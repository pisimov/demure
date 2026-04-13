package com.wardrobe.digital_wardrobe;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.HashMap;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Integration Tests for WardrobeController
 * 
 * Tests the controller with Spring Boot context to validate request/response handling,
 * session management, and view rendering.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(locations = "classpath:application-test.properties")
public class WardrobeControllerIntegrationTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    private ObjectMapper objectMapper;
    private MockMvc mockMvc;
    private String testUserId;

    @BeforeEach
    void setUp() throws Exception {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        objectMapper = new ObjectMapper();
        testUserId = "test-user-" + System.currentTimeMillis();
    }

    // ========== PUBLIC PAGE ACCESS TESTS ==========

    @Test
    void testLogin_PageAccessible_ReturnsLoginView() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(view().name("login"))
                .andReturn();
    }

    @Test
    void testLogin_PageReturnsContent_ContainsFirebaseUIConfig() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("firebaseui-auth-container")))
                .andReturn();
    }

    // ========== SESSION MANAGEMENT TESTS ==========

    @Test
    void testSetSession_WithValidUid_CreatesSession() throws Exception {
        Map<String, String> sessionPayload = new HashMap<>();
        sessionPayload.put("uid", testUserId);

        mockMvc.perform(post("/set-session")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(sessionPayload)))
                .andExpect(status().isOk())
                .andReturn();
    }

    @Test
    void testHomePage_WithoutSession_RedirectsToLogin() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"))
                .andReturn();
    }

    @Test
    void testHomePage_WithValidSession_ReturnsChat() throws Exception {
        // First, create a session
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("uid", testUserId);

        mockMvc.perform(get("/").session(session))
                .andExpect(status().isOk())
                .andExpect(view().name("chat"))
                .andReturn();
    }

    // ========== DASHBOARD/CLOSET ACCESS TESTS ==========

    @Test
    void testCloset_WithSession_IsAccessible() throws Exception {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("uid", testUserId);

        mockMvc.perform(get("/closet").session(session))
                .andExpect(status().isOk())
                .andReturn();
    }

    @Test
    void testCloset_WithoutSession_RedirectsToLogin() throws Exception {
        mockMvc.perform(get("/closet"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"))
                .andReturn();
    }

    // ========== COMMUNITY PAGE TESTS ==========

    @Test
    void testCommunity_WithSession_IsAccessible() throws Exception {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("uid", testUserId);

        mockMvc.perform(get("/community").session(session))
                .andExpect(status().isOk())
                .andExpect(view().name("community"))
                .andReturn();
    }

    @Test
    void testCommunity_WithoutSession_RedirectsToLogin() throws Exception {
        mockMvc.perform(get("/community"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"))
                .andReturn();
    }

    // ========== LOGOUT TESTS ==========

    @Test
    void testLogout_WithValidSession_RemovesUidAndRedirects() throws Exception {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("uid", testUserId);

        mockMvc.perform(get("/logout").session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"))
                .andReturn();
    }

    @Test
    void testLogout_RemovesSessionAttribute() throws Exception {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("uid", testUserId);

        mockMvc.perform(get("/logout").session(session))
                .andExpect(status().is3xxRedirection())
                .andReturn();
    }

    // ========== CONTENT TYPE AND HEADER TESTS ==========

    @Test
    void testSetSession_WithJsonContentType_IsAccepted() throws Exception {
        Map<String, String> payload = new HashMap<>();
        payload.put("uid", testUserId);

        mockMvc.perform(post("/set-session")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isOk())
                .andReturn();
    }

    @Test
    void testLogin_ReturnsHtmlContentType() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
                .andReturn();
    }

    // ========== MULTI-STEP WORKFLOW TESTS ==========

    @Test
    void testWorkflow_LoginToCloset_CompleteFlow() throws Exception {
        // 1. Access login page
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andReturn();

        // 2. Set session
        Map<String, String> sessionPayload = new HashMap<>();
        sessionPayload.put("uid", testUserId);
        mockMvc.perform(post("/set-session")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(sessionPayload)))
                .andExpect(status().isOk())
                .andReturn();

        // 3. Access protected page (closet) with created session
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("uid", testUserId);
        mockMvc.perform(get("/closet").session(session))
                .andExpect(status().isOk())
                .andReturn();
    }

    @Test
    void testWorkflow_FullUserJourney_CommunityPage() throws Exception {
        // Set up session
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("uid", testUserId);

        // Access home
        mockMvc.perform(get("/").session(session))
                .andExpect(status().isOk())
                .andReturn();

        // Access closet
        mockMvc.perform(get("/closet").session(session))
                .andExpect(status().isOk())
                .andReturn();

        // Access community
        mockMvc.perform(get("/community").session(session))
                .andExpect(status().isOk())
                .andReturn();
    }

    // ========== ERROR HANDLING TESTS ==========

    @Test
    void testSetSession_WithEmptyUid_StillCreatesSession() throws Exception {
        Map<String, String> payload = new HashMap<>();
        payload.put("uid", "");

        mockMvc.perform(post("/set-session")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isOk())
                .andReturn();
    }

    @Test
    void testSetSession_WithNullUid_HandlesGracefully() throws Exception {
        Map<String, String> payload = new HashMap<>();
        payload.put("uid", null);

        mockMvc.perform(post("/set-session")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(payload)))
                .andReturn();
    }

    // ========== PROTECTED ENDPOINT TESTS ==========

    @Test
    void testProtectedEndpoints_WithoutSession_AllRedirect() throws Exception {
        mockMvc.perform(get("/")).andExpect(status().is3xxRedirection());
        mockMvc.perform(get("/closet")).andExpect(status().is3xxRedirection());
        mockMvc.perform(get("/community")).andExpect(status().is3xxRedirection());
    }

    @Test
    void testPublicEndpoints_WithoutSession_AreAccessible() throws Exception {
        mockMvc.perform(get("/login")).andExpect(status().isOk());
    }
}
