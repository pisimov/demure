package com.wardrobe.digital_wardrobe;

import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.Firestore;
import com.google.firebase.cloud.FirestoreClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import jakarta.servlet.http.HttpSession;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Controller
public class WardrobeController {

    @Autowired
    private FirebaseService firebaseService;

    @Autowired
    private GeminiService geminiService;

    /**
     * NEW HOMEPAGE: The Style Assistant (Chat)
     * This is the absolute root "/".
     */
    @GetMapping("/")
    public String home(HttpSession session) {
        String uid = (String) session.getAttribute("uid");
        if (uid == null) return "redirect:/login";
        return "chat";
    }

    /**
     * CLOSET PAGE: The Wardrobe (dashboard.html)
     * This handles filters specifically for the /closet path.
     */
    @GetMapping("/closet")
    public String closet(HttpSession session,
                         @RequestParam(value = "cat", defaultValue = "All") String category,
                         Model model) throws Exception {
        String uid = (String) session.getAttribute("uid");
        if (uid == null) return "redirect:/login";

        // Fetching items via FirebaseService using the 'cat' param
        List<ClothingItem> items = firebaseService.getItems(uid, category);

        model.addAttribute("items", items);
        model.addAttribute("selectedCat", category);
        return "dashboard";
    }

    @PostMapping("/api/chat")
    @ResponseBody
    public Map<String, String> handleChat(@RequestBody Map<String, String> payload, HttpSession session) {
        String userMessage = payload.get("message");
        String uid = (String) session.getAttribute("uid");
        Map<String, String> response = new HashMap<>();

        try {
            // FIX: Use firebaseService instead of the non-existent wardrobeRepository
            // We fetch "All" items so the AI has the full context of the closet
            List<ClothingItem> myItems = firebaseService.getItems(uid, "All");

            // Call Gemini with the message and the list of items
            String aiReply = geminiService.getSuggestion(userMessage, myItems);

            response.put("response", aiReply);
        } catch (Exception e) {
            e.printStackTrace();
            response.put("response", "I'm having trouble accessing your closet right now.");
        }

        return response;
    }

    @PostMapping("/upload")
    @ResponseBody
    public ClothingItem upload(HttpSession session,
                               @RequestParam("file") MultipartFile file,
                               @RequestParam("name") String name,
                               @RequestParam("category") String category) throws Exception {
        String uid = (String) session.getAttribute("uid");
        if (uid == null) throw new RuntimeException("Unauthorized");

        String url = firebaseService.uploadAndGetUrl(file);
        ClothingItem item = new ClothingItem(uid, name, category, url);
        firebaseService.saveItem(item);
        return item;
    }

    @PostMapping("/delete-selected")
    public String deleteSelected(@RequestParam(value = "selectedIds", required = false) List<String> ids) throws Exception {
        if (ids != null) {
            Firestore db = FirestoreClient.getFirestore();
            for (String id : ids) {
                DocumentSnapshot doc = db.collection("clothes").document(id).get().get();
                if (doc.exists()) {
                    firebaseService.deleteItem(id, doc.getString("imageUrl"));
                }
            }
        }
        return "redirect:/closet";
    }

    @GetMapping("/community")
    public String community(HttpSession session) {
        if (session.getAttribute("uid") == null) return "redirect:/login";
        return "community";
    }

    @GetMapping("/login") public String loginPage() { return "login"; }

    @GetMapping("/logout")
    public String logout(HttpSession session) {
        session.invalidate();
        return "redirect:/login";
    }

    @PostMapping("/set-session")
    @ResponseBody
    public ResponseEntity<String> setSession(@RequestBody Map<String, String> payload, HttpSession session) {
        session.setAttribute("uid", payload.get("uid"));
        return ResponseEntity.ok("Session set");
    }
}