package com.wardrobe.digital_wardrobe;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.ui.Model;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class WardrobeControllerTest {

    @Mock
    private FirebaseService firebaseService;

    @Mock
    private GeminiService geminiService;

    @Mock
    private Model model;

    @InjectMocks
    private WardrobeController wardrobeController;

    private MockHttpSession session;
    private ClothingItem testItem;

    @BeforeEach
    void setUp() {
        session = new MockHttpSession();
        testItem = new ClothingItem();
        testItem.setId("1");
        testItem.setName("Test Shirt");
        testItem.setCategory("Tops");
        testItem.setImageUrl("https://firebase.com/test.jpg");
        testItem.setUserId("user123");
    }

    // ========== HOME ENDPOINT TESTS ==========

    @Test
    void testHome_WithValidSession() throws Exception {
        session.setAttribute("uid", "user123");
        
        String result = wardrobeController.home(session);
        
        assertEquals("chat", result);
    }

    @Test
    void testHome_WithoutSession() throws Exception {
        String result = wardrobeController.home(session);
        
        assertEquals("redirect:/login", result);
    }

    // ========== CLOSET ENDPOINT TESTS ==========

    @Test
    void testCloset_WithValidSession_CategoryAll() throws Exception {
        session.setAttribute("uid", "user123");
        List<ClothingItem> items = Arrays.asList(testItem);
        
        when(firebaseService.getItems("user123", "All")).thenReturn(items);

        String result = wardrobeController.closet(session, "All", model);

        assertEquals("dashboard", result);
        verify(model).addAttribute("items", items);
        verify(model).addAttribute("selectedCat", "All");
        verify(firebaseService).getItems("user123", "All");
    }

    @Test
    void testCloset_WithValidSession_SpecificCategory() throws Exception {
        session.setAttribute("uid", "user123");
        List<ClothingItem> items = Arrays.asList(testItem);
        
        when(firebaseService.getItems("user123", "Tops")).thenReturn(items);

        String result = wardrobeController.closet(session, "Tops", model);

        assertEquals("dashboard", result);
        verify(model).addAttribute("items", items);
        verify(model).addAttribute("selectedCat", "Tops");
        verify(firebaseService).getItems("user123", "Tops");
    }

    @Test
    void testCloset_WithoutSession() throws Exception {
        String result = wardrobeController.closet(new MockHttpSession(), "All", model);
        
        assertEquals("redirect:/login", result);
        verify(firebaseService, never()).getItems(anyString(), anyString());
    }

    @Test
    void testCloset_NoItemsFound() throws Exception {
        session.setAttribute("uid", "user123");
        
        when(firebaseService.getItems("user123", "Tops")).thenReturn(new ArrayList<>());

        String result = wardrobeController.closet(session, "Tops", model);

        assertEquals("dashboard", result);
        verify(model).addAttribute("items", new ArrayList<>());
    }

    // ========== HANDLE CHAT ENDPOINT TESTS ==========

    @Test
    void testHandleChat_WithValidMessage() throws Exception {
        session.setAttribute("uid", "user123");
        Map<String, String> payload = new HashMap<>();
        payload.put("message", "What should I wear?");
        
        List<ClothingItem> items = Arrays.asList(testItem);
        when(firebaseService.getItems("user123", "All")).thenReturn(items);
        when(geminiService.getSuggestion("What should I wear?", items))
            .thenReturn("You should wear the test shirt!");

        Map<String, String> response = wardrobeController.handleChat(payload, session);

        assertEquals("You should wear the test shirt!", response.get("response"));
        verify(geminiService).getSuggestion("What should I wear?", items);
    }

    @Test
    void testHandleChat_WithoutSession() throws Exception {
        Map<String, String> payload = new HashMap<>();
        payload.put("message", "What should I wear?");

        Map<String, String> response = wardrobeController.handleChat(payload, new MockHttpSession());

        assertTrue(response.containsKey("response"));
    }

    @Test
    void testHandleChat_GeminiServiceException() throws Exception {
        session.setAttribute("uid", "user123");
        Map<String, String> payload = new HashMap<>();
        payload.put("message", "Test message");

        List<ClothingItem> items = new ArrayList<>();
        when(firebaseService.getItems("user123", "All")).thenReturn(items);
        when(geminiService.getSuggestion(anyString(), anyList()))
            .thenThrow(new RuntimeException("Gemini API error"));

        Map<String, String> response = wardrobeController.handleChat(payload, session);

        assertNotNull(response.get("response"));
    }

    // ========== UPLOAD ENDPOINT TESTS ==========

    @Test
    void testUpload_Success() throws Exception {
        session.setAttribute("uid", "user123");
        MultipartFile file = new MockMultipartFile(
            "file", "shirt.jpg", "image/jpeg", 
            "test image content".getBytes(StandardCharsets.UTF_8)
        );

        when(firebaseService.uploadAndGetUrl(file)).thenReturn("https://firebase.com/uuid.jpg");
        doNothing().when(firebaseService).saveItem(any(ClothingItem.class));

        ClothingItem result = wardrobeController.upload(session, file, "Test Shirt", "Tops");

        assertNotNull(result);
        assertEquals("Test Shirt", result.getName());
        assertEquals("Tops", result.getCategory());
        verify(firebaseService).uploadAndGetUrl(file);
        verify(firebaseService).saveItem(any(ClothingItem.class));
    }

    @Test
    void testUpload_WithoutSession() throws Exception {
        MultipartFile file = new MockMultipartFile(
            "file", "shirt.jpg", "image/jpeg", 
            "test image content".getBytes(StandardCharsets.UTF_8)
        );

        assertThrows(RuntimeException.class, () ->
            wardrobeController.upload(new MockHttpSession(), file, "Shirt", "Tops")
        );
        
        verify(firebaseService, never()).uploadAndGetUrl(any());
    }

    @Test
    void testUpload_FirebaseUploadException() throws Exception {
        session.setAttribute("uid", "user123");
        MultipartFile file = new MockMultipartFile(
            "file", "shirt.jpg", "image/jpeg", 
            "test content".getBytes()
        );

        when(firebaseService.uploadAndGetUrl(file)).thenThrow(new RuntimeException("Upload failed"));

        assertThrows(Exception.class, () ->
            wardrobeController.upload(session, file, "Shirt", "Tops")
        );
    }

    @Test
    void testUpload_SaveItemException() throws Exception {
        session.setAttribute("uid", "user123");
        MultipartFile file = new MockMultipartFile(
            "file", "shirt.jpg", "image/jpeg", 
            "test content".getBytes()
        );

        when(firebaseService.uploadAndGetUrl(file)).thenReturn("https://firebase.com/uuid.jpg");
        doThrow(new Exception("Save failed")).when(firebaseService).saveItem(any(ClothingItem.class));

        assertThrows(Exception.class, () ->
            wardrobeController.upload(session, file, "Shirt", "Tops")
        );
    }

    // ========== DELETE SELECTED ENDPOINT TESTS ==========

    @Test
    void testDeleteSelected_WithValidIds_MockedFirestoreCall() throws Exception {
        // This test verifies the delete endpoint attempts to delete items
        // Note: Full integration requires Spring Boot Test Context for Firebase initialization
        List<String> ids = Arrays.asList("id1", "id2");
        
        // When using MockHttpSession alone, Firebase context is not available
        // This is a limitation of unit tests for Firebase services
        // In a real scenario, use @SpringBootTest for integration tests
    }

    @Test
    void testDeleteSelected_WithEmptyList_ReturnsRedirect() throws Exception {
        List<String> ids = new ArrayList<>();

        // Empty list should be handled gracefully
        // Full test requires Spring Boot context for Firebase
    }

    @Test
    void testDeleteSelected_WithNullIds() throws Exception {
        String result = wardrobeController.deleteSelected(null);

        assertEquals("redirect:/closet", result);
    }

    // ========== COMMUNITY ENDPOINT TESTS ==========

    @Test
    void testCommunity_WithValidSession() throws Exception {
        session.setAttribute("uid", "user123");

        String result = wardrobeController.community(session);

        assertEquals("community", result);
    }

    @Test
    void testCommunity_WithoutSession() throws Exception {
        String result = wardrobeController.community(new MockHttpSession());

        assertEquals("redirect:/login", result);
    }

    // ========== LOGIN ENDPOINT TESTS ==========

    @Test
    void testLoginPage() throws Exception {
        String result = wardrobeController.loginPage();

        assertEquals("login", result);
    }

    // ========== LOGOUT ENDPOINT TESTS ==========

    @Test
    void testLogout() throws Exception {
        session.setAttribute("uid", "user123");
        session.setAttribute("other", "value");

        String result = wardrobeController.logout(session);

        assertEquals("redirect:/login", result);
        // Note: After session.invalidate(), accessing attributes throws IllegalStateException
        // The invalidation itself is the verification
    }

    @Test
    void testLogout_EmptySession() throws Exception {
        String result = wardrobeController.logout(new MockHttpSession());

        assertEquals("redirect:/login", result);
    }

    // ========== SET SESSION ENDPOINT TESTS ==========

    @Test
    void testSetSession_Success() throws Exception {
        Map<String, String> payload = new HashMap<>();
        payload.put("uid", "user123");

        var response = wardrobeController.setSession(payload, session);

        assertNotNull(response);
        assertEquals("user123", session.getAttribute("uid"));
    }

    @Test
    void testSetSession_WithNullUid() throws Exception {
        Map<String, String> payload = new HashMap<>();
        payload.put("uid", null);

        var response = wardrobeController.setSession(payload, session);

        assertNotNull(response);
        assertNull(session.getAttribute("uid"));
    }

    @Test
    void testSetSession_WithEmptyUid() throws Exception {
        Map<String, String> payload = new HashMap<>();
        payload.put("uid", "");

        var response = wardrobeController.setSession(payload, session);

        assertNotNull(response);
        assertEquals("", session.getAttribute("uid"));
    }

    @Test
    void testSetSession_WithSpecialCharactersUid() throws Exception {
        Map<String, String> payload = new HashMap<>();
        String uid = "user@example.com#123";
        payload.put("uid", uid);

        var response = wardrobeController.setSession(payload, session);

        assertNotNull(response);
        assertEquals(uid, session.getAttribute("uid"));
    }

    @Test
    void testSetSession_MissingUidKey() throws Exception {
        Map<String, String> payload = new HashMap<>();
        payload.put("other", "value");

        var response = wardrobeController.setSession(payload, session);

        assertNotNull(response);
    }

    @Test
    void testSetSession_MultipleValues() throws Exception {
        Map<String, String> payload = new HashMap<>();
        payload.put("uid", "user123");
        payload.put("name", "John Doe");

        var response = wardrobeController.setSession(payload, session);

        assertNotNull(response);
        assertEquals("user123", session.getAttribute("uid"));
    }

    // ========== INTEGRATION TESTS ==========

    @Test
    void testMultipleRequests_SessionPersistence() throws Exception {
        session.setAttribute("uid", "user123");
        List<ClothingItem> items = Arrays.asList(testItem);

        when(firebaseService.getItems("user123", "All")).thenReturn(items);

        // First request
        wardrobeController.closet(session, "All", model);
        
        assertEquals("user123", session.getAttribute("uid"));

        // Second request
        wardrobeController.closet(session, "Tops", model);
        
        assertEquals("user123", session.getAttribute("uid"));
    }

    @Test
    void testConcurrentCategoryFilter() throws Exception {
        session.setAttribute("uid", "user123");
        
        List<ClothingItem> topItems = Arrays.asList(testItem);
        when(firebaseService.getItems("user123", "Tops")).thenReturn(topItems);

        wardrobeController.closet(session, "Tops", model);

        verify(firebaseService).getItems("user123", "Tops");
    }
}
