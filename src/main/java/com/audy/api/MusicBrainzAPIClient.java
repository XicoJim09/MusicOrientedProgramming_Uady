package com.audy.api;

import com.audy.util.JsonParser;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Dedicated module for MusicBrainz API communication (RNF-05).
 * Enforces mandatory User-Agent, 1 req/sec rate limit (RNF-04),
 * and automatic retry on 503 Busy (RNF-02).
 * FIX: generic artist lookup for ALL artists (removed Nirvana hardcode).
 */
public class MusicBrainzAPIClient {
    private static final String BASE_URL = "https://musicbrainz.org/ws/2";
    private static final String USER_AGENT =
            "AudyDiscoverySystem/1.0 (https://github.com/audy-project; contact@uady.mx)";
    private static final long MIN_REQUEST_INTERVAL_MS = 1200; // > 1 second rate limit

    private final HttpClient httpClient;
    private long lastRequestTime = 0;
    private String lastValidJsonResponse = "";
    private final Map<String, List<String>> recordingGenres = Collections.synchronizedMap(
            new LinkedHashMap<String, List<String>>(32, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, List<String>> eldest) {
                    return size() > 128;
                }
            });

    public MusicBrainzAPIClient() {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(8))
                .build();
    }

    private synchronized void enforceRateLimit() throws InterruptedException {
        long now = System.currentTimeMillis();
        long elapsed = now - lastRequestTime;
        if (elapsed < MIN_REQUEST_INTERVAL_MS) {
            Thread.sleep(MIN_REQUEST_INTERVAL_MS - elapsed);
        }
        lastRequestTime = System.currentTimeMillis();
    }

    // Executes GET request with automatic retry if MusicBrainz server is busy (HTTP 503).
    private String executeGetWithRetry(String url) throws Exception {
        int maxRetries = 3;
        for (int attempt = 1; attempt <= maxRetries; attempt++) {
            enforceRateLimit();

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("User-Agent", USER_AGENT)
                    .header("Accept", "application/json")
                    .timeout(Duration.ofSeconds(8))
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 200) {
                this.lastValidJsonResponse = response.body();
                return response.body();
            }

            if (attempt < maxRetries && (response.statusCode() == 503 || response.statusCode() == 429)) {
                System.out.println("   [MusicBrainz busy (HTTP " + response.statusCode()
                        + "), retrying in 2s... (" + attempt + "/" + maxRetries + ")]");
                Thread.sleep(2000);
            } else {
                throw new APIClientException(
                        "MusicBrainz server error (HTTP " + response.statusCode() + ")", null, true);
            }
        }
        return "";
    }

    /** Finds the exact recording by ISRC and keeps its strongest genre tags. */
    @SuppressWarnings("unchecked")
    public List<String> fetchRecordingGenres(String isrc) throws APIClientException {
        if (isrc == null) return List.of();
        String code = isrc.replace("-", "").strip().toUpperCase(Locale.ROOT);
        if (!code.matches("[A-Z]{2}[A-Z0-9]{3}\\d{7}")) return List.of();

        List<String> cached = recordingGenres.get(code);
        if (cached != null) return cached;

        try {
            String query = URLEncoder.encode("isrc:" + code, StandardCharsets.UTF_8);
            String url = BASE_URL + "/recording?query=" + query + "&limit=5&fmt=json";
            Map<String, Object> search = JsonParser.parseObject(executeGetWithRetry(url));
            List<String> genres = List.of();
            for (Object item : JsonParser.getArray(search, "recordings")) {
                if (!(item instanceof Map)) continue;
                Map<String, Object> recording = (Map<String, Object>) item;
                String mbid = JsonParser.getString(recording, "id");
                if (mbid.isBlank() || !JsonParser.getArray(recording, "isrcs").contains(code)) continue;
                Map<String, Object> detail = JsonParser.parseObject(executeGetWithRetry(
                        BASE_URL + "/recording/" + mbid + "?inc=genres&fmt=json"));
                genres = strongestGenres(JsonParser.getArray(detail, "genres"));
                break;
            }
            recordingGenres.put(code, genres);
            return genres;
        } catch (APIClientException e) {
            throw e;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new APIClientException("MusicBrainz request interrupted.", e, true);
        } catch (Exception e) {
            throw new APIClientException("Failed to fetch recording genres from MusicBrainz.", e, true);
        }
    }

    @SuppressWarnings("unchecked")
    private List<String> strongestGenres(List<Object> items) {
        List<Map<String, Object>> genres = new ArrayList<>();
        for (Object item : items) {
            if (item instanceof Map) genres.add((Map<String, Object>) item);
        }
        genres.sort(Comparator.comparingInt((Map<String, Object> genre) ->
                JsonParser.getInt(genre, "count", 1)).reversed());
        if (genres.isEmpty()) return List.of();
        int minimumVotes = Math.max(1, (JsonParser.getInt(genres.get(0), "count", 1) + 1) / 2);
        List<String> names = new ArrayList<>();
        for (Map<String, Object> genre : genres) {
            if (JsonParser.getInt(genre, "count", 1) < minimumVotes) break;
            String name = JsonParser.getString(genre, "name");
            if (!name.isBlank()) names.add(name);
        }
        return List.copyOf(names);
    }

    /** Retained for callers that used the former artist-based lookup. */
    public List<String> fetchTrackTags(String trackTitle, String artistName) throws APIClientException {
        return fetchArtistGenres(artistName);
    }

    /** Looks up the artist's genres as a fallback for missing recording and album data. */
    @SuppressWarnings("unchecked")
    public List<String> fetchArtistGenres(String artistName) throws APIClientException {
        if (artistName == null || artistName.isBlank()) return List.of();
        try {
            // Step 1: Search for the artist by name to obtain their MBID
            String encodedArtist = URLEncoder.encode(artistName, StandardCharsets.UTF_8);
            String searchUrl = BASE_URL + "/artist/?query=artist:" + encodedArtist + "&limit=1&fmt=json";
            String searchBody = executeGetWithRetry(searchUrl);

            Map<String, Object> searchJson = JsonParser.parseObject(searchBody);
            List<Object> artists = JsonParser.getArray(searchJson, "artists");

            if (artists.isEmpty()) {
                return new ArrayList<>();
            }

            Map<String, Object> firstArtist = (Map<String, Object>) artists.get(0);
            String mbid = JsonParser.getString(firstArtist, "id");

            // If no MBID found, try extracting genres from the search result directly
            if (mbid.isEmpty()) {
                return extractGenresFromObject(firstArtist);
            }

            // Step 2: Lookup artist by MBID with genres included
            String lookupUrl = BASE_URL + "/artist/" + mbid + "?inc=genres&fmt=json";
            String lookupBody = executeGetWithRetry(lookupUrl);

            Map<String, Object> lookupJson = JsonParser.parseObject(lookupBody);
            return extractGenresFromObject(lookupJson);

        } catch (APIClientException e) {
            throw e;
        } catch (Exception e) {
            throw new APIClientException(
                    "Failed to connect to MusicBrainz API. Please check your internet connection.", e, true
            );
        }
    }

    // Returns the raw JSON response for rubric evidence documentation.
    public String fetchRawRecordingJson(String trackTitle, String artistName) throws APIClientException {
        if (!lastValidJsonResponse.isEmpty()) {
            return lastValidJsonResponse;
        }
        try {
            String encodedArtist = URLEncoder.encode(artistName, StandardCharsets.UTF_8);
            String url = BASE_URL + "/artist/?query=artist:" + encodedArtist + "&limit=1&fmt=json";
            return executeGetWithRetry(url);
        } catch (Exception e) {
            throw new APIClientException("Error fetching raw MusicBrainz JSON", e, true);
        }
    }

    // Extracts genre names from a MusicBrainz JSON object (max 10).
    @SuppressWarnings("unchecked")
    private List<String> extractGenresFromObject(Map<String, Object> json) {
        List<String> genres = new ArrayList<>();
        // Try "genres" array first, then "tags"
        for (String key : new String[]{"genres", "tags"}) {
            List<Object> items = JsonParser.getArray(json, key);
            for (Object item : items) {
                if (item instanceof Map) {
                    String name = JsonParser.getString((Map<String, Object>) item, "name")
                            .toLowerCase().trim();
                    if (!name.isEmpty() && !genres.contains(name)) {
                        genres.add(name);
                    }
                    if (genres.size() >= 10) return genres;
                }
            }
        }
        return genres;
    }
}
