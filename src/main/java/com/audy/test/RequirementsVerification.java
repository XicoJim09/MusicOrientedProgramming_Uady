package com.audy.test;

import com.audy.api.APIClientException;
import com.audy.api.DeezerAPIClient;
import com.audy.api.MusicBrainzAPIClient;
import com.audy.models.Artist;
import com.audy.models.Track;
import com.audy.services.DiscoveryEngine;
import com.audy.util.JsonParser;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Requirements verification test runner (F8).
 * Runs unit tests for RF and RNF without requiring API access.
 * Usage: java -cp out com.audy.test.RequirementsVerification
 */
public class RequirementsVerification {

    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) {
        System.out.println("======================================================");
        System.out.println("   AUDY — Requirements Verification Test Suite (F8)   ");
        System.out.println("======================================================\n");

        section("JSON Parser (foundation for RF-02/03/05/06/07)");
        testJsonObject();
        testJsonArray();
        testJsonNested();
        testJsonEscaped();
        testJsonNumbers();

        section("RNF-03: No duplicates — Track.equals() & hashCode()");
        testTrackEqualityById();
        testTrackEqualityByTitleArtist();
        testTrackNotEqual();
        testNoDuplicatesInSet();

        section("RF-07: Adaptive popularity filter thresholds");
        testPopularityMainstream();
        testPopularityMidTier();
        testPopularityUnderground();

        section("RNF-04: Debounce >= 300 ms (DiscoveryEngine)");
        testDebounceBlocksRapidCalls();

        section("RF-11 / RNF-02: Error handling — APIClientException");
        testRetryableException();
        testNonRetryableException();
        testExceptionChaining();

        section("RF-10: Empty / null input handling");
        testEmptySearchQuery();
        testNullPredictiveInput();
        testNullReferenceTrack();

        section("Track-based recommendations");
        testRecommendationStyleAndDiversity();
        testRecommendationsUseSelectedTrackGenres("folk", "folk rock", "Rock Folk", "Indie Folk", "rock");
        testRecommendationsUseSelectedTrackGenres("techno", "melodic techno", "Melodic-Techno", "Dub Techno", "house");
        testRecommendationsUseSelectedTrackGenres("hip hop", "jazz hip hop", "Jazz Hip-Hop", "Instrumental Hip Hop", "jazz");
        testRecommendationsUseSelectedTrackGenres("flamenco", "flamenco rock", "Rock Flamenco", "Flamenco Pop", "rock");
        testAlternativeRecommendationsUseArtistsAsFallback();
        testAlternativePopUsesGenrePlaylistsBeforeCharts();
        testGenreRecommendationsPreferDifferentArtists();
        testRecommendationFallback();
        testAdditionalRecommendationBatches();
        testRepeatedSearchRotatesBothBatches();

        section("RF-05 / RF-06: Model construction");
        testTrackConstruction();
        testArtistConstruction();

        // Summary
        System.out.println("\n======================================================");
        System.out.printf("   TOTAL: %d PASSED  |  %d FAILED%n", passed, failed);
        System.out.println("======================================================");
        if (failed > 0) System.exit(1);
    }

    // ---- JSON Parser Tests ----

    private static void testJsonObject() {
        Map<String, Object> obj = JsonParser.parseObject("{\"name\":\"AUDY\",\"version\":1}");
        verify("Parse simple object — string field", "AUDY".equals(JsonParser.getString(obj, "name")));
        verify("Parse simple object — int field", JsonParser.getInt(obj, "version", 0) == 1);
    }

    private static void testJsonArray() {
        List<Object> arr = JsonParser.parseArray("[\"rock\",\"pop\",\"jazz\"]");
        verify("Parse string array — size", arr.size() == 3);
        verify("Parse string array — content", "pop".equals(arr.get(1)));
    }

    @SuppressWarnings("unchecked")
    private static void testJsonNested() {
        String json = "{\"tracks\":{\"items\":[{\"id\":\"abc\",\"name\":\"Song\"}]}}";
        Map<String, Object> root = JsonParser.parseObject(json);
        Map<String, Object> tracks = JsonParser.getObject(root, "tracks");
        List<Object> items = JsonParser.getArray(tracks, "items");
        verify("Nested object — items count", items.size() == 1);
        Map<String, Object> item = (Map<String, Object>) items.get(0);
        verify("Nested object — id extraction", "abc".equals(JsonParser.getString(item, "id")));
    }

    private static void testJsonEscaped() {
        Map<String, Object> obj = JsonParser.parseObject("{\"msg\":\"hello\\nworld\",\"q\":\"she said \\\"hi\\\"\"}");
        verify("Escaped newline", "hello\nworld".equals(JsonParser.getString(obj, "msg")));
        verify("Escaped quotes", "she said \"hi\"".equals(JsonParser.getString(obj, "q")));
    }

    private static void testJsonNumbers() {
        Map<String, Object> obj = JsonParser.parseObject("{\"int\":42,\"neg\":-7,\"float\":3.14}");
        verify("Parse integer", JsonParser.getInt(obj, "int", 0) == 42);
        verify("Parse negative", JsonParser.getInt(obj, "neg", 0) == -7);
        Object f = obj.get("float");
        verify("Parse float", f instanceof Double && Math.abs((Double) f - 3.14) < 0.001);
    }

    // ---- RNF-03: Deduplication ----

    private static void testTrackEqualityById() {
        Track a = makeTrack("id1", "Song A", "Artist X");
        Track b = makeTrack("id1", "Song A", "Artist X");
        verify("Same ID → equals true", a.equals(b));
    }

    private static void testTrackEqualityByTitleArtist() {
        Track a = makeTrack("id1", "My Song", "Band");
        Track b = makeTrack("id2", "my song", "band");
        verify("Same title+artist (case-insensitive) → equals true", a.equals(b));
    }

    private static void testTrackNotEqual() {
        Track a = makeTrack("id1", "Song A", "Artist X");
        Track b = makeTrack("id2", "Song B", "Artist Y");
        verify("Different tracks → equals false", !a.equals(b));
    }

    private static void testNoDuplicatesInSet() {
        Track a = makeTrack("id1", "Song", "Artist");
        Track b = makeTrack("id1", "Song", "Artist");
        Track c = makeTrack("id2", "song", "artist"); // same title+artist, different ID
        Set<Track> set = new LinkedHashSet<>();
        set.add(a);
        set.add(b);
        set.add(c);
        verify("Set filters duplicates correctly (expected 1, got " + set.size() + ")", set.size() == 1);
    }

    // ---- RF-07: Popularity thresholds ----

    private static void testPopularityMainstream() {
        int[] bounds = computePopBounds(85);
        verify("Mainstream (pop=85): min=25", bounds[0] == 25);
        verify("Mainstream (pop=85): max=65", bounds[1] == 65);
    }

    private static void testPopularityMidTier() {
        int[] bounds = computePopBounds(50);
        verify("Mid-tier (pop=50): min=max(15,30)=30", bounds[0] == 30);
        verify("Mid-tier (pop=50): max=min(75,65)=65", bounds[1] == 65);
    }

    private static void testPopularityUnderground() {
        int[] bounds = computePopBounds(15);
        verify("Underground (pop=15): min=10", bounds[0] == 10);
        verify("Underground (pop=15): max=50", bounds[1] == 50);
    }

    // ---- RNF-04: Debounce ----

    private static void testDebounceBlocksRapidCalls() {
        // DiscoveryEngine blocks calls within 300 ms of each other
        DiscoveryEngine engine = new DiscoveryEngine(null, null);
        try {
            List<Track> first = engine.getPredictiveSuggestions(null);
            // Immediate second call (< 300 ms) should return empty
            List<Track> second = engine.getPredictiveSuggestions("test");
            verify("Debounce blocks rapid second call → empty list", second.isEmpty());
        } catch (Exception e) {
            verify("Debounce test threw unexpected exception", false);
        }
    }

    // ---- RF-11 / RNF-02: Error handling ----

    private static void testRetryableException() {
        APIClientException ex = new APIClientException("Network error", null, true);
        verify("Retryable exception → isRetryable true", ex.isRetryable());
    }

    private static void testNonRetryableException() {
        APIClientException ex = new APIClientException("Invalid credentials", null, false);
        verify("Non-retryable exception → isRetryable false", !ex.isRetryable());
    }

    private static void testExceptionChaining() {
        Exception cause = new RuntimeException("root cause");
        APIClientException ex = new APIClientException("wrapper", cause, true);
        verify("Exception chaining preserves cause", ex.getCause() == cause);
        verify("Exception message preserved", ex.getMessage().equals("wrapper"));
    }

    // ---- RF-10: Empty/null handling ----

    private static void testEmptySearchQuery() {
        DiscoveryEngine engine = new DiscoveryEngine(null, null);
        try {
            List<Track> result = engine.searchMatches("");
            verify("Empty query → empty result", result.isEmpty());
            result = engine.searchMatches("   ");
            verify("Whitespace query → empty result", result.isEmpty());
            result = engine.searchMatches(null);
            verify("Null query → empty result", result.isEmpty());
        } catch (Exception e) {
            verify("Empty search should not throw", false);
        }
    }

    private static void testNullPredictiveInput() {
        DiscoveryEngine engine = new DiscoveryEngine(null, null);
        try {
            List<Track> result = engine.getPredictiveSuggestions(null);
            verify("Null predict input → empty result", result.isEmpty());
        } catch (Exception e) {
            verify("Null predict should not throw", false);
        }
    }

    private static void testNullReferenceTrack() {
        DiscoveryEngine engine = new DiscoveryEngine(null, null);
        try {
            engine.generateRecommendations(null);
            verify("Null reference → should throw", false);
        } catch (APIClientException e) {
            verify("Null reference → APIClientException thrown", true);
            verify("Null reference → non-retryable", !e.isRetryable());
        }
    }

    // ---- RF-05 / RF-06: Models ----

    private static void testTrackConstruction() {
        Track t = makeTrack("x", "Title", "Artist");
        verify("Track.getId()", "x".equals(t.getId()));
        verify("Track.getTitle()", "Title".equals(t.getTitle()));
        verify("Track.getPopularity() default", t.getPopularity() == 50);
    }

    private static void testArtistConstruction() {
        Artist a = new Artist("a1", "Beatles", Arrays.asList("rock", "pop"));
        verify("Artist.getName()", "Beatles".equals(a.getName()));
        verify("Artist.getGenres() size", a.getGenres().size() == 2);
    }

    // ==== Helpers ====

    private static void testRecommendationStyleAndDiversity() {
        Artist referenceArtist = new Artist("99", "Taylor Swift", List.of("pop"));
        Track country = new Track("1", "Tim McGraw", referenceArtist, List.of(), 50, "", "", "");
        country.setDeezerAlbumId("200");
        country.setIsrc("USCJY0603008");
        Track albumFallback = new Track("2", "Teardrops On My Guitar", referenceArtist, List.of(), 50, "", "", "");
        albumFallback.setDeezerAlbumId("100");
        albumFallback.setIsrc("USCJY0603009");
        Track pop = new Track("3", "Blank Space", referenceArtist, List.of(), 50, "", "", "");
        pop.setDeezerAlbumId("200");

        List<Track> countryTracks = new ArrayList<>();
        for (int i = 0; i < 22; i++) {
            String artistName = i < 4 ? "Country artist 0" : "Country artist " + i / 2;
            Track candidate = makeTrack("c" + i, "Country " + i, artistName);
            if (i >= 4) candidate.setPopularity(55);
            candidate.setDeezerAlbumId("100");
            countryTracks.add(candidate);
        }
        Track duplicateTitle = makeTrack("duplicate-title", "COUNTRY 0!", "Country Artist 0");
        duplicateTitle.setDeezerAlbumId("100");
        countryTracks.add(duplicateTitle);
        Track rereleasedSeed = makeTrack("c99", "Tim McGraw (Deluxe)", "Taylor Swift");
        rereleasedSeed.setDeezerAlbumId("100");
        rereleasedSeed.setIsrc(country.getIsrc());
        countryTracks.add(rereleasedSeed);

        List<Track> popTracks = new ArrayList<>();
        for (int i = 0; i < 14; i++) {
            Track candidate = makeTrack("p" + i, "Pop " + i, "Pop artist " + i);
            candidate.setDeezerAlbumId("200");
            popTracks.add(candidate);
        }

        DeezerAPIClient deezer = new DeezerAPIClient() {
            @Override public List<String> getAlbumGenres(String albumId) {
                return List.of(albumId.equals("100") ? "Country" : "Pop");
            }
            @Override public Map<String, String> getGenres() {
                return Map.of("84", "Country", "132", "Pop");
            }
            @Override public List<Track> getGenreTopTracks(String genreId, int limit) {
                return genreId.equals("84") ? countryTracks : popTracks;
            }
            @Override public List<Track> getGenrePlaylistTracks(String genre, int limit) {
                return List.of();
            }
            @Override public List<Artist> getRelatedArtists(String artistId) {
                return List.of();
            }
            @Override public List<Track> getArtistTopTracks(String artistId, int limit) {
                return popTracks;
            }
            @Override public List<Track> getArtistRadioTracks(String artistId, int limit) {
                return List.of();
            }
            @Override public Track getTrack(String trackId) {
                return pop;
            }
        };
        MusicBrainzAPIClient musicBrainz = new MusicBrainzAPIClient() {
            @Override public List<String> fetchRecordingGenres(String isrc) throws APIClientException {
                if (country.getIsrc().equals(isrc)) return List.of("country pop", "pop rock", "pop");
                throw new APIClientException("Unavailable in this test", null, true);
            }
        };

        try {
            DiscoveryEngine engine = new DiscoveryEngine(deezer, null, musicBrainz);
            List<Track> first = engine.generateRecommendations(country);
            List<Track> second = engine.generateRecommendations(albumFallback);
            List<Track> third = engine.generateRecommendations(pop);
            verify("Recording genre outranks the album and artist genres",
                    first.size() >= 10 && first.stream().allMatch(track -> track.getGenres().contains("Country")));
            verify("Country seed falls back to its album if MusicBrainz fails",
                    second.size() >= 10 && second.stream().allMatch(track -> track.getGenres().contains("Country")));
            verify("A pop seed from the same artist has pop recommendations",
                    third.size() >= 10 && third.stream().allMatch(track -> track.getGenres().contains("Pop")));
            verify("Seed recording is excluded even if the title and Deezer ID change", !first.contains(rereleasedSeed));
            verify("Alternate catalog IDs with the same normalized title and artist never appear together",
                    first.stream().filter(track -> Set.of("c0", "duplicate-title").contains(track.getId())).count() <= 1);
            Set<String> firstIds = first.stream().limit(10).map(Track::getId).collect(Collectors.toSet());
            verify("Next search uses unseen tracks when equally relevant candidates are available",
                    second.stream().limit(10).noneMatch(track -> firstIds.contains(track.getId())));
            verify("Top ten includes at most two tracks per artist when alternatives exist",
                    first.stream().limit(10).collect(Collectors.groupingBy(
                            track -> track.getArtist().getName(), Collectors.counting()))
                            .values().stream().allMatch(count -> count <= 2));
        } catch (APIClientException e) {
            verify("Track recommendations use the configured providers", false);
        }
    }

    private static void testRecommendationsUseSelectedTrackGenres(String broaderGenre, String subgenre,
                                                                  String alternateLabel, String relatedStyle,
                                                                  String unrelatedGenre) {
        Track seed = makeTrack("1", "Reference song", "Reference artist");
        seed.getArtist().setId("99");
        seed.setDeezerAlbumId("84");
        seed.setIsrc("USCJY0603008");
        List<Track> broaderTracks = new ArrayList<>();
        List<Track> specificTracks = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            Track broad = makeTrack("broad-" + i, "Broad song " + i, "Broad artist " + i);
            broad.setGenres(List.of(i % 2 == 0 ? broaderGenre : relatedStyle));
            broaderTracks.add(broad);
            Track specific = makeTrack("specific-" + i, "Specific song " + i, "Specific artist " + i);
            specific.setGenres(List.of(i % 2 == 0 ? alternateLabel : "indie " + subgenre));
            specific.setPopularity(65);
            specificTracks.add(specific);
        }
        Track fromPlaylist = makeTrack("playlist-track", "Playlist song", "Playlist artist");
        fromPlaylist.setGenres(List.of(broaderGenre));
        Track unrelated = makeTrack("unrelated", "Unrelated song", "Unrelated artist");
        unrelated.setGenres(List.of(unrelatedGenre));

        List<Track> precisePlaylist = new ArrayList<>(specificTracks.subList(0, 6));
        precisePlaylist.add(fromPlaylist);
        precisePlaylist.add(unrelated);
        List<String> playlistQueries = Collections.synchronizedList(new ArrayList<>());
        Set<String> expectedQueries = Set.of(broaderGenre, subgenre);
        DeezerAPIClient deezer = new DeezerAPIClient() {
            @Override public List<Artist> getRelatedArtists(String artistId) { throw new AssertionError(artistId); }
            @Override public List<Track> getArtistRadioTracks(String artistId, int limit) { throw new AssertionError(artistId); }
            @Override public List<String> getAlbumGenres(String albumId) { return List.of(broaderGenre); }
            @Override public Map<String, String> getGenres() { return Map.of(); }
            @Override public List<Track> getGenrePlaylistTracks(String genre, int limit) {
                playlistQueries.add(genre);
                return genre.equals(subgenre) ? precisePlaylist : broaderTracks;
            }
        };
        MusicBrainzAPIClient musicBrainz = new MusicBrainzAPIClient() {
            @Override public List<String> fetchRecordingGenres(String isrc) {
                return List.of(broaderGenre, subgenre, unrelatedGenre);
            }
        };
        try {
            List<Track> recommendations = new DiscoveryEngine(deezer, null, musicBrainz).generateRecommendations(seed);
            verify(subgenre + " and its broader genre supply the initial candidate pool",
                    playlistQueries.size() == 2 && new HashSet<>(playlistQueries).equals(expectedQueries)
                            && recommendations.size() == 10);
            verify(subgenre + " labels outrank playlist evidence, followed by the broader genre",
                    recommendations.size() == 10 && recommendations.subList(0, 6).containsAll(specificTracks.subList(0, 6))
                            && recommendations.get(6).equals(fromPlaylist)
                            && broaderTracks.containsAll(recommendations.subList(7, 10)));

            precisePlaylist.clear();
            precisePlaylist.addAll(specificTracks);
            playlistQueries.clear();
            recommendations = new DiscoveryEngine(deezer, null, musicBrainz).generateRecommendations(seed);
            verify(broaderGenre + " is fetched alongside a full pool of " + subgenre + " candidates",
                    playlistQueries.size() == 2 && new HashSet<>(playlistQueries).equals(expectedQueries)
                            && recommendations.size() == 10
                            && specificTracks.containsAll(recommendations.subList(0, 7))
                            && broaderTracks.containsAll(recommendations.subList(7, 10)));

            precisePlaylist.clear();
            recommendations = new DiscoveryEngine(deezer, null, musicBrainz).generateRecommendations(seed);
            verify(broaderGenre + " fills the batch when there are no " + subgenre + " candidates",
                    recommendations.size() == 10 && broaderTracks.containsAll(recommendations));

            seed.setGenres(List.of(subgenre));
            precisePlaylist.addAll(specificTracks);
            playlistQueries.clear();
            recommendations = new DiscoveryEngine(deezer, null, null).generateRecommendations(seed);
            verify(subgenre + " is read from the selected track when the album only gives a broader genre",
                    playlistQueries.size() == 2 && new HashSet<>(playlistQueries).equals(expectedQueries)
                            && recommendations.size() == 10
                            && specificTracks.containsAll(recommendations.subList(0, 7))
                            && broaderTracks.containsAll(recommendations.subList(7, 10)));
        } catch (APIClientException e) {
            verify(subgenre + " recommendations use both genre levels", false);
        }
    }

    private static void testAlternativeRecommendationsUseArtistsAsFallback() {
        Track seed = new Track("1", "Tally", new Artist("99", "Twenty One Pilots", List.of()),
                List.of(), 60, "", "", "");
        seed.setDeezerAlbumId("85");
        seed.setIsrc("USAT22505508");
        List<Track> radio = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            Track track = makeTrack("alt" + i, "Alternative track " + i, "Related artist " + i);
            track.setDeezerAlbumId("85");
            radio.add(track);
        }
        Track regional = makeTrack("local", "Regional chart entry", "Unrelated artist");
        regional.setGenres(List.of("Rock", "Alternativo"));
        List<String> sources = new ArrayList<>();
        DeezerAPIClient deezer = new DeezerAPIClient() {
            @Override public List<Artist> getRelatedArtists(String artistId) { throw new AssertionError(artistId); }
            @Override public List<Track> getArtistRadioTracks(String artistId, int limit) {
                sources.add("radio");
                return radio;
            }
            @Override public List<String> getAlbumGenres(String albumId) { return List.of("Alternativo"); }
            @Override public Map<String, String> getGenres() { return Map.of("85", "Alternativo"); }
            @Override public List<Track> getGenreTopTracks(String genreId, int limit) {
                sources.add("chart");
                return List.of(regional);
            }
            @Override public List<Track> getGenrePlaylistTracks(String genre, int limit) {
                sources.add("playlist");
                return List.of();
            }
        };
        MusicBrainzAPIClient musicBrainz = new MusicBrainzAPIClient() {
            @Override public List<String> fetchRecordingGenres(String isrc) {
                return List.of("alternative rock", "indie rock", "pop rock");
            }
        };
        try {
            List<Track> recommendations = new DiscoveryEngine(deezer, null, musicBrainz).generateRecommendations(seed);
            verify("Artist radio supplements the matching genre chart when the genre sources have too few artists",
                    sources.equals(List.of("playlist", "chart", "radio")) && recommendations.size() == 10
                            && recommendations.contains(regional) && recommendations.stream().filter(radio::contains).count() == 9);
        } catch (APIClientException e) {
            verify("Alternative recommendations use artist-related catalog", false);
        }
    }

    private static void testAlternativePopUsesGenrePlaylistsBeforeCharts() {
        Track seed = new Track("1", "One Way", new Artist("99", "Twenty One Pilots", List.of()),
                List.of(), 50, "", "", "");
        seed.setDeezerAlbumId("85");
        seed.setIsrc("USAT22505506");
        List<Track> broaderPlaylist = new ArrayList<>();
        List<Track> playlists = new ArrayList<>();
        List<Track> charts = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            Track track = makeTrack("local-" + i, "Regional title " + i, "Chart artist " + i);
            track.setGenres(List.of("Alternativo"));
            charts.add(track);
            Track contextual = makeTrack("related-" + i, "Contextual title " + i, "Related artist " + i);
            contextual.setGenres(List.of(i < 8 ? "Alternativo" : "Indie Pop"));
            contextual.setPopularity(80);
            (i < 8 ? broaderPlaylist : playlists).add(contextual);
        }
        List<String> chartQueries = new ArrayList<>();
        DeezerAPIClient deezer = new DeezerAPIClient() {
            @Override public List<Artist> getRelatedArtists(String artistId) { throw new AssertionError(artistId); }
            @Override public List<Track> getArtistRadioTracks(String artistId, int limit) { throw new AssertionError(artistId); }
            @Override public List<String> getAlbumGenres(String albumId) { return List.of("Alternativo"); }
            @Override public Map<String, String> getGenres() { return Map.of("85", "Alternativo", "132", "Pop"); }
            @Override public List<Track> getGenreTopTracks(String genreId, int limit) {
                chartQueries.add(genreId);
                return charts;
            }
            @Override public List<Track> getGenrePlaylistTracks(String genre, int limit) {
                return genre.equals("alternative pop") ? playlists : broaderPlaylist;
            }
        };
        MusicBrainzAPIClient musicBrainz = new MusicBrainzAPIClient() {
            @Override public List<String> fetchRecordingGenres(String isrc) {
                return List.of("alternative pop", "pop rock", "synth-pop");
            }
        };
        try {
            DiscoveryEngine engine = new DiscoveryEngine(deezer, null, musicBrainz);
            List<Track> recommendations = engine.generateRecommendations(seed);
            verify("Alternative pop uses both genre playlists without opening regional charts or artist radio",
                    recommendations.size() == 10 && recommendations.containsAll(broaderPlaylist)
                            && recommendations.containsAll(playlists) && chartQueries.isEmpty());
            playlists.clear();
            List<Track> supplemented = engine.generateRecommendations(seed);
            verify("When playlists are sparse, only the matching alternative chart is consulted",
                    supplemented.size() == 10 && supplemented.stream().anyMatch(charts::contains)
                            && chartQueries.equals(List.of("85")));
        } catch (APIClientException e) {
            verify("Alternative pop uses the recording and album style together", false);
        }
    }

    private static void testGenreRecommendationsPreferDifferentArtists() {
        Track seed = new Track("1", "Reference", new Artist("99", "Seed artist", List.of()),
                List.of("techno"), 50, "", "", "");
        seed.setDeezerAlbumId("84");
        seed.setIsrc("USCJY0603008");
        List<Track> playlist = new ArrayList<>();
        for (int artist = 0; artist < 20; artist++) {
            for (int song = 0; song < 2; song++) {
                Track track = makeTrack("genre-" + artist + "-" + song, "Song " + song, "Artist " + artist);
                track.setPopularity(artist < 10 ? 50 : 65);
                playlist.add(track);
            }
        }
        DeezerAPIClient deezer = new DeezerAPIClient() {
            @Override public List<String> getAlbumGenres(String albumId) { return List.of("techno"); }
            @Override public List<Track> getGenrePlaylistTracks(String genre, int limit) { return playlist; }
            @Override public Map<String, String> getGenres() { throw new AssertionError("Genre playlist has enough artists"); }
            @Override public List<Artist> getRelatedArtists(String artistId) { throw new AssertionError(artistId); }
            @Override public List<Track> getArtistRadioTracks(String artistId, int limit) { throw new AssertionError(artistId); }
        };
        try {
            DiscoveryEngine engine = new DiscoveryEngine(deezer, null, null);
            List<Track> first = engine.generateRecommendations(seed);
            List<Track> second = engine.generateMoreRecommendations(seed, first);
            Set<String> firstArtists = first.stream().map(track -> track.getArtist().getName()).collect(Collectors.toSet());
            Set<String> secondArtists = second.stream().map(track -> track.getArtist().getName()).collect(Collectors.toSet());
            verify("The genre playlist supplies one track per artist when enough artists are available",
                    first.size() == 10 && firstArtists.size() == 10);
            verify("More songs prefers ten different artists from the genre playlist to previously shown artists",
                    second.size() == 10 && secondArtists.size() == 10 && Collections.disjoint(firstArtists, secondArtists));

            DiscoveryEngine reopenedEngine = new DiscoveryEngine(deezer, null, null);
            List<Track> beforeReopen = reopenedEngine.generateRecommendations(seed);
            List<Track> afterReopen = reopenedEngine.generateRecommendations(seed);
            Set<String> beforeArtists = beforeReopen.stream()
                    .map(track -> track.getArtist().getName()).collect(Collectors.toSet());
            verify("Reopening a search favors different artists even when old artists have more tracks",
                    afterReopen.size() == 10 && afterReopen.stream()
                            .noneMatch(track -> beforeArtists.contains(track.getArtist().getName())));
        } catch (APIClientException e) {
            verify("Genre recommendations use different artists", false);
        }
    }

    private static void testRecommendationFallback() {
        Track reference = makeTrack("1", "Seed", "Seed Artist");
        reference.setIsrc("USCJY0603008");
        reference.setDeezerAlbumId("100");
        List<Track> tracks = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            Track track = makeTrack("fallback" + i, "Song " + i, "Same artist");
            track.setPopularity(99);
            tracks.add(track);
        }
        DeezerAPIClient deezer = new DeezerAPIClient() {
            @Override public String resolveArtistId(String name) { return ""; }
            @Override public List<String> getAlbumGenres(String albumId) { return List.of(); }
            @Override public List<Track> searchTracks(String query, int limit) { return tracks; }
        };
        try {
            List<Track> recommendations = new DiscoveryEngine(deezer, null, null).generateRecommendations(reference);
            verify("Fills the top ten with unique candidates when there are few artists and no genre data",
                    recommendations.size() == 10 && new HashSet<>(recommendations).size() == 10);
        } catch (APIClientException e) {
            verify("Small catalog falls back to available tracks", false);
        }
    }

    private static void testAdditionalRecommendationBatches() {
        Track seed = new Track("1", "Reference", new Artist("99", "Seed artist", List.of()),
                List.of("country"), 50, "", "", "");
        seed.setDeezerAlbumId("84");
        seed.setIsrc("USCJY0603008");
        List<Artist> peers = new ArrayList<>();
        Map<String, List<Track>> tracksByArtist = new HashMap<>();
        for (int i = 0; i < 10; i++) {
            String artistId = String.valueOf(100 + i);
            Artist artist = new Artist(artistId, "Related artist " + i, List.of());
            peers.add(artist);
            List<Track> tracks = new ArrayList<>();
            for (int j = 0; j < 4; j++) {
                Track track = new Track("peer-" + i + "-" + j, "Track " + j, artist, List.of("country pop"),
                        50, "", "", "");
                tracks.add(track);
            }
            tracksByArtist.put(artistId, tracks);
        }
        Track original = tracksByArtist.get("100").get(0);
        original.setIsrc("USCJY0603009");
        original.setGenres(List.of("country"));
        Track duplicate = makeTrack("reissue", "A Different Title", "A Different Credit");
        duplicate.setGenres(List.of("country pop"));
        duplicate.setIsrc("USCJY0603009");
        Track offGenre = makeTrack("off-genre", "A pop song", "Related artist 9");
        offGenre.setGenres(List.of("pop"));
        List<Track> lastArtistTracks = tracksByArtist.get("109");
        lastArtistTracks.remove(3);
        lastArtistTracks.add(duplicate);
        lastArtistTracks.add(offGenre);

        DeezerAPIClient deezer = new DeezerAPIClient() {
            @Override public List<Artist> getRelatedArtists(String artistId) { return peers; }
            @Override public List<Track> getArtistTopTracks(String artistId, int limit) {
                return tracksByArtist.getOrDefault(artistId, List.of());
            }
            @Override public List<String> getAlbumGenres(String albumId) { return List.of("Country"); }
            @Override public List<Track> getArtistRadioTracks(String artistId, int limit) { return List.of(); }
            @Override public Map<String, String> getGenres() { return Map.of(); }
            @Override public List<Track> getGenrePlaylistTracks(String genre, int limit) { return List.of(); }
            @Override public List<Track> searchTracks(String query, int limit) { return List.of(); }
        };
        try {
            DiscoveryEngine engine = new DiscoveryEngine(deezer, null, null);
            List<Track> first = engine.generateRecommendations(seed);
            List<Track> shown = new ArrayList<>(first);
            List<Track> second = engine.generateMoreRecommendations(seed, shown);
            shown.addAll(second);
            List<Track> third = engine.generateMoreRecommendations(seed, shown);
            shown.addAll(third);
            List<Track> fourth = engine.generateMoreRecommendations(seed, shown);
            shown.addAll(fourth);
            verify("More songs explores additional artists and returns a batch of up to ten",
                    first.size() == 10 && second.size() == 10 && third.size() == 10 && fourth.size() == 9);
            verify("All batches of a single search are disjoint",
                    shown.stream().map(Track::getId).distinct().count() == shown.size());
            verify("More songs excludes alternate IDs for a previously shown recording and out-of-genre tracks",
                    first.contains(original) && !shown.contains(duplicate) && !shown.contains(offGenre));
            verify("More songs returns empty when all compatible candidates have been shown",
                    engine.generateMoreRecommendations(seed, shown).isEmpty());
        } catch (APIClientException e) {
            verify("Additional batches use the selected track and displayed history", false);
        }
    }

    private static void testRepeatedSearchRotatesBothBatches() {
        Artist seedArtist = new Artist("99", "Seed artist", List.of());
        Track seed = new Track("1", "Reference", seedArtist, List.of(), 50, "", "", "");
        seed.setDeezerAlbumId("84");
        seed.setIsrc("USCJY0603008");
        List<Track> candidates = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            Track candidate = makeTrack("variant-" + i, "Track " + i, "Related artist " + i);
            candidate.setGenres(List.of(i < 10 ? "Country" : "Country pop"));
            candidates.add(candidate);
        }
        DeezerAPIClient deezer = new DeezerAPIClient() {
            @Override public List<Artist> getRelatedArtists(String artistId) { return List.of(); }
            @Override public List<Track> getArtistTopTracks(String artistId, int limit) { return List.of(); }
            @Override public List<Track> getArtistRadioTracks(String artistId, int limit) { return candidates; }
            @Override public List<String> getAlbumGenres(String albumId) { return List.of("Country"); }
            @Override public List<Track> getGenrePlaylistTracks(String genre, int limit) { return List.of(); }
            @Override public Map<String, String> getGenres() { return Map.of(); }
        };
        try {
            DiscoveryEngine engine = new DiscoveryEngine(deezer, null, null);
            List<Track> first = engine.generateRecommendations(seed);
            List<Track> second = engine.generateMoreRecommendations(seed, first);
            List<Track> repeatedFirst = engine.generateRecommendations(seed);
            List<Track> repeatedSecond = engine.generateMoreRecommendations(seed, repeatedFirst);

            verify("Reopening the same reference rotates the first batch when equivalent tracks are available",
                    first.size() == 10 && repeatedFirst.size() == 10
                            && first.stream().noneMatch(repeatedFirst::contains));
            verify("The next batch of a reopened search also favors tracks absent from the recent batches",
                    second.size() == 10 && repeatedSecond.size() == 10
                            && second.stream().noneMatch(repeatedSecond::contains)
                            && repeatedFirst.stream().noneMatch(repeatedSecond::contains));
        } catch (APIClientException e) {
            verify("Reopening a reference uses recent recommendation history", false);
        }
    }

    private static Track makeTrack(String id, String title, String artistName) {
        Artist artist = new Artist("art_" + artistName, artistName, new ArrayList<>());
        return new Track(id, title, artist, new ArrayList<>(), 50, "", "", "");
    }

    /** Replicates DiscoveryEngine popularity-bound logic for unit testing (RF-07). */
    private static int[] computePopBounds(int refPop) {
        int minPop, maxPop;
        if (refPop > 70)       { minPop = 25; maxPop = 65; }
        else if (refPop >= 30) { minPop = Math.max(15, refPop - 20); maxPop = Math.min(75, refPop + 15); }
        else                   { minPop = 10; maxPop = 50; }
        return new int[]{minPop, maxPop};
    }

    private static void section(String name) {
        System.out.println("\n--- " + name + " ---");
    }

    private static void verify(String testName, boolean condition) {
        if (condition) {
            System.out.println("  PASS: " + testName);
            passed++;
        } else {
            System.out.println("  FAIL: " + testName);
            failed++;
        }
    }
}
