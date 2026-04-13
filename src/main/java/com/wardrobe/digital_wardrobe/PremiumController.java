package com.wardrobe.digital_wardrobe;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class PremiumController {

    @GetMapping("/premium")
    public String premiumPage() {
        // This returns the name of your HTML file (premium.html)
        // located in src/main/resources/templates
        return "premium";
    }
}