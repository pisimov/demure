package com.wardrobe.digital_wardrobe;

import com.google.cloud.vertexai.VertexAI;
import com.google.cloud.vertexai.generativeai.GenerativeModel;
import com.google.cloud.vertexai.generativeai.ResponseHandler;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
public class GeminiService {

    @Value("${google.project.id}")
    private String projectId;

    @Value("${google.location:us-central1}")
    private String location;

    public String getSuggestion(String userMessage, List<ClothingItem> wardrobeItems) throws Exception {
        StringBuilder wardrobeContext = new StringBuilder();
        if (wardrobeItems != null) {
            for (int i = 0; i < wardrobeItems.size(); i++) {
                wardrobeContext.append(String.format("- %s (ID: [CLOSET_%d])\n", wardrobeItems.get(i).getName(), i));
            }
        }

        String systemPrompt = """
            You are "Demure", an elite fashion stylist.
            
            IMAGE RULE (STRICT):
            For new recommendations, use this exact URL format to avoid Heroku/Unsplash 404 errors:
            ![Product](https://images.unsplash.com/photo-1539109136881-3be0616acf4b?auto=format&fit=crop&w=400&q=80&sig=fashion-[ITEM])
            
            Replace [ITEM] with a specific fashion keyword (e.g., 'black-heels', 'tan-leather-bag', 'navy-blazer'). 
            Do NOT use generic terms like 'product' which trigger the smartwatch image. 
            The 'sig' parameter ensures the CDN fetches a unique fashion-related image.

            LINK RULE:
            [Purchase from Retailer](https://www.google.com/search?tbm=shop&q=buy+official+[ITEM])
            
            USER WARDROBE:
            %s
            """.formatted(wardrobeContext.toString());

        try (VertexAI vertexAI = new VertexAI(projectId, location)) {
            // Using the requested gemini-2.5-flash model
            GenerativeModel model = new GenerativeModel("gemini-2.5-flash", vertexAI);
            var response = model.generateContent(systemPrompt + "\n\nUser: " + userMessage);
            String botReply = ResponseHandler.getText(response);

            // Correctly inject your actual closet images
            if (wardrobeItems != null) {
                for (int i = 0; i < wardrobeItems.size(); i++) {
                    ClothingItem item = wardrobeItems.get(i);
                    String replacement = String.format("\n**Your %s**\n![%s](%s)\n",
                            item.getName(), item.getName(), item.getImageUrl());
                    botReply = botReply.replace("[CLOSET_" + i + "]", replacement);
                }
            }
            return botReply;
        }
    }
}