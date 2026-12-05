package com.audy.controllers;

import com.audy.api.APIClientException;
import com.audy.models.Track;
import com.audy.services.DiscoveryEngine;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "*")
public class AudyRestController {

    private final DiscoveryEngine discoveryEngine;

    public AudyRestController() {
        this.discoveryEngine = new DiscoveryEngine();
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "OK", "app", "AUDY Web");
    }

    @GetMapping("/predict")
    public ResponseEntity<?> predict(@RequestParam("q") String query) {
        try {
            List<Track> suggestions = discoveryEngine.getPredictiveSuggestions(query);
            return ResponseEntity.ok(suggestions);
        } catch (APIClientException e) {
            return ResponseEntity.internalServerError()
                    .body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/search")
    public ResponseEntity<?> search(@RequestParam("q") String query) {
        try {
            List<Track> matches = discoveryEngine.searchMatches(query);
            return ResponseEntity.ok(matches);
        } catch (APIClientException e) {
            return ResponseEntity.internalServerError()
                    .body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/recommendations")
    public ResponseEntity<?> recommendations(@RequestBody Track referenceTrack) {
        try {
            List<Track> recs = discoveryEngine.generateRecommendations(referenceTrack);
            return ResponseEntity.ok(recs);
        } catch (APIClientException e) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", e.getMessage()));
        }
    }
}