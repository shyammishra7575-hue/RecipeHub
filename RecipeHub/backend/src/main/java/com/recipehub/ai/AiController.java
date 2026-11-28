package com.recipehub.ai;

import com.recipehub.ai.AiDtos.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/ai")
@Tag(name = "AI Assistant")
public class AiController {
    private final AiService service;

    public AiController(AiService service) {
        this.service = service;
    }

    @GetMapping("/status")
    @Operation(summary = "Whether the LLM provider is enabled, or the rule-based fallback is active")
    public AiStatus status() {
        return service.status();
    }

    @PostMapping("/suggestions")
    @Operation(summary = "Recipe ideas from ingredients, leftovers or favorites (signed-in users)")
    public SuggestResponse suggest(@Valid @RequestBody SuggestRequest req) {
        return service.suggest(req);
    }

    @PostMapping("/substitutions")
    @Operation(summary = "Ingredient substitutions (signed-in users)")
    public SubstitutionResponse substitutions(@Valid @RequestBody SubstitutionRequest req) {
        return service.substitutions(req);
    }
}
