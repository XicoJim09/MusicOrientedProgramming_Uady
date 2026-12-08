package com.audy.services;

import com.audy.api.APIClientException;
import com.audy.api.DeezerAPIClient;
import com.audy.api.MusicBrainzAPIClient;
import com.audy.api.SpotifyAPIClient;
import com.audy.models.Artist;
import com.audy.models.Track;
import com.audy.services.RecommendationRanker.GenreProfile;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Predicate;

/**
 * Logic engine implementing discovery, debounce, and filtering rules.
 * Uses Deezer for discovery, MusicBrainz for recording genres, and Spotify as a catalog fallback.
 */
public class DiscoveryEngine {
    private final DeezerAPIClient deezerApi;
    private final SpotifyAPIClient spotifyApi;
    private final MusicBrainzAPIClient musicBrainzApi;
    private final RecommendationRanker ranker = new RecommendationRanker();
    private long lastKeystrokeTimestamp = 0;

    private static final long DEBOUNCE_DELAY_MS = 300; // RNF-04: >= 300 ms wait
    private static final int MAX_ALBUM_LOOKUPS = 34;
    private static final ExecutorService CATALOG_REQUESTS = Executors.newFixedThreadPool(6, task -> {
        Thread thread = new Thread(task, "audy-catalog");
        thread.setDaemon(true);
        return thread;
    });

    public DiscoveryEngine() {
        this(new DeezerAPIClient(), new SpotifyAPIClient(), new MusicBrainzAPIClient());
    }

    public DiscoveryEngine(SpotifyAPIClient spotifyApi, MusicBrainzAPIClient musicBrainzApi) {
        this(new DeezerAPIClient(), spotifyApi, musicBrainzApi);
    }

    public DiscoveryEngine(DeezerAPIClient deezerApi, SpotifyAPIClient spotifyApi, MusicBrainzAPIClient musicBrainzApi) {
        this.deezerApi = deezerApi;
        this.spotifyApi = spotifyApi;
        this.musicBrainzApi = musicBrainzApi;
    }

    /**
     * Handles predictive search suggestions while typing (RF-02) with a 300ms debounce (RNF-04).
     */
    public List<Track> getPredictiveSuggestions(String partialText) throws APIClientException {
        long currentTime = System.currentTimeMillis();
        if (currentTime - lastKeystrokeTimestamp < DEBOUNCE_DELAY_MS) {
            return new ArrayList<>();
        }
        lastKeystrokeTimestamp = currentTime;

        if (partialText == null || partialText.trim().isEmpty()) {
            return new ArrayList<>();
        }

        if (deezerApi != null) {
            try {
                return deezerApi.searchTracks(partialText.trim(), 5);
            } catch (APIClientException e) {
                if (spotifyApi != null) {
                    try {
                        return spotifyApi.searchTracks(partialText.trim(), 5);
                    } catch (Exception ignored) {}
                }
                throw e;
            }
        }
        if (spotifyApi != null) {
            return spotifyApi.searchTracks(partialText.trim(), 5);
        }
        return new ArrayList<>();
    }

    /**
     * Executes full search when the user presses Enter (RF-03).
     */
    public List<Track> searchMatches(String query) throws APIClientException {
        if (query == null || query.trim().isEmpty()) {
            return new ArrayList<>();
        }

        if (deezerApi != null) {
            try {
                return deezerApi.searchTracks(query.trim(), 20);
            } catch (APIClientException e) {
                if (spotifyApi != null) {
                    try {
                        return spotifyApi.searchTracks(query.trim(), 20);
                    } catch (Exception ignored) {}
                }
                throw e;
            }
        }
        if (spotifyApi != null) {
            return spotifyApi.searchTracks(query.trim(), 20);
        }
        return new ArrayList<>();
    }

    public List<Track> generateRecommendations(Track referenceTrack) throws APIClientException {
        return generateRecommendations(referenceTrack, List.of(), false);
    }

    public List<Track> generateMoreRecommendations(Track referenceTrack, List<Track> shownTracks)
            throws APIClientException {
        return generateRecommendations(referenceTrack, shownTracks, true);
    }

    private List<Track> generateRecommendations(Track referenceTrack, List<Track> shownTracks, boolean additionalBatch)
            throws APIClientException {
        if (referenceTrack == null || referenceTrack.getArtist() == null) {
            throw new APIClientException("Invalid reference track selected.", null, false);
        }

        Track catalogTrack = resolveCatalogTrack(referenceTrack);
        Set<String> excluded = RecommendationRanker.keys(referenceTrack);
        excluded.addAll(RecommendationRanker.keys(catalogTrack));
        Map<String, Integer> shownArtists = new HashMap<>();
        for (Track track : shownTracks) {
            excluded.addAll(RecommendationRanker.keys(track));
            shownArtists.merge(RecommendationRanker.artistKey(track), 1, Integer::sum);
        }

        String artistName = referenceTrack.getArtist().getName();
        List<String> genres = getReferenceGenres(referenceTrack, catalogTrack);

        List<Track> candidates = new ArrayList<>();
        Set<Track> genreCandidates = Collections.newSetFromMap(new IdentityHashMap<>());
        Set<String> subgenrePlaylistIds = new HashSet<>();
        GenreProfile profile = RecommendationRanker.genreProfile(genres, candidates);
        if (deezerApi != null && !genres.isEmpty()) {
            profile = addGenreCandidates(candidates, genres, profile, excluded, subgenrePlaylistIds, shownArtists,
                    additionalBatch);
            genreCandidates.addAll(candidates);
        }
        if (deezerApi != null && needsDiverseTracks(candidates, genres, profile, subgenrePlaylistIds, shownArtists)) {
            String artistId = catalogTrack.getArtist().getId();
            if (!genres.isEmpty() && isNumericId(artistId)) {
                int radioLimit = additionalBatch ? 32 : 16;
                addCandidates(candidates, optional(() -> deezerApi.getArtistRadioTracks(artistId, radioLimit), List.of()),
                        excluded);
                profile = RecommendationRanker.genreProfile(genres, candidates);
            }
            if (needsDiverseTracks(candidates, genres, profile, subgenrePlaylistIds, shownArtists)) {
                addCandidates(candidates, getPeerTracks(catalogTrack, additionalBatch), excluded);
                profile = RecommendationRanker.genreProfile(genres, candidates);
            }
        }

        List<String> fallbackGenres = additionalBatch ? genres : List.of();
        if (deezerApi != null && needsMoreTracks(candidates, fallbackGenres, Integer.MAX_VALUE,
                profile, subgenrePlaylistIds)) {
            int searchLimit = additionalBatch ? 30 : 15;
            addCandidates(candidates, optional(() -> deezerApi.searchTracks(artistName, searchLimit), List.of()), excluded);
        }
        // Spotify's search results in AUDY carry no genre metadata.
        if (spotifyApi != null && fallbackGenres.isEmpty()
                && needsMoreTracks(candidates, List.of(), Integer.MAX_VALUE, profile, subgenrePlaylistIds)) {
            addCandidates(candidates, optional(() -> spotifyApi.searchTracks(artistName, 15), List.of()), excluded);
        }

        if (Thread.currentThread().isInterrupted()) {
            throw new APIClientException("Recommendation request interrupted.", null, true);
        }
        return ranker.rank(referenceTrack, genres, candidates, genreCandidates, profile, subgenrePlaylistIds,
                shownArtists, additionalBatch);
    }

    private GenreProfile addGenreCandidates(List<Track> candidates, List<String> genres, GenreProfile profile,
                                            Set<String> excluded, Set<String> subgenrePlaylistIds,
                                            Map<String, Integer> shownArtists, boolean additionalBatch) {
        int playlistLimit = additionalBatch ? 16 : 8;
        String genre = profile.subgenre.isEmpty() ? genres.get(0) : profile.subgenre;
        CompletableFuture<List<Track>> broaderPlaylist = profile.hasBroaderGenre()
                ? CompletableFuture.supplyAsync(() -> getGenrePlaylist(profile.broaderGenre, playlistLimit), CATALOG_REQUESTS)
                : CompletableFuture.completedFuture(List.of());

        addCandidates(candidates, getGenrePlaylist(genre, playlistLimit), excluded);
        GenreProfile resolved = RecommendationRanker.genreProfile(genres, candidates);
        for (Track track : candidates) {
            String id = track.getId();
            if (id != null && !id.isBlank() && resolved.match(track.getGenres(), true) >= RecommendationRanker.PLAYLIST_MATCH) {
                subgenrePlaylistIds.add(id);
            }
        }
        List<Track> broaderTracks = !profile.hasBroaderGenre() && resolved.hasBroaderGenre()
                ? getGenrePlaylist(resolved.broaderGenre, playlistLimit) : broaderPlaylist.join();
        addCandidates(candidates, broaderTracks, excluded);
        if (!needsDiverseTracks(candidates, genres, resolved, subgenrePlaylistIds, shownArtists)) return resolved;

        int chartLimit = additionalBatch ? 32 : 24;
        Map<String, String> catalog = optional(deezerApi::getGenres, Map.of());
        String genreId = findCatalogGenre(catalog, genres, 2, 3);
        if (!genreId.isEmpty()) {
            addCandidates(candidates, optional(() -> deezerApi.getGenreTopTracks(genreId, chartLimit), List.of()), excluded);
        }

        if (needsMoreTracks(candidates, genres, Integer.MAX_VALUE, resolved, subgenrePlaylistIds)) {
            String neighboringGenre = findCatalogGenre(catalog, genres, 1, 1);
            if (!neighboringGenre.isEmpty()) {
                int neighborLimit = additionalBatch ? 24 : 12;
                addCandidates(candidates, optional(() -> deezerApi.getGenreTopTracks(neighboringGenre, neighborLimit),
                        List.of()), excluded);
            }
        }
        return RecommendationRanker.genreProfile(genres, candidates);
    }

    private List<Track> getGenrePlaylist(String genre, int limit) {
        return optional(() -> deezerApi.getGenrePlaylistTracks(genre, limit), List.of());
    }

    private Track resolveCatalogTrack(Track reference) {
        if (deezerApi == null) return reference;
        String isrc = reference.getIsrc();
        if (isNumericId(reference.getId())) {
            if (isNumericId(reference.getDeezerAlbumId()) && isrc != null && !isrc.isBlank()) return reference;
            Track detail = optional(() -> deezerApi.getTrack(reference.getId()), null);
            return detail == null ? reference : detail;
        }

        if (isrc != null && isrc.matches("[A-Za-z]{2}[A-Za-z0-9]{3}\\d{7}")) {
            Track detail = optional(() -> deezerApi.getTrack("isrc:" + isrc), null);
            if (detail != null && isrc.equalsIgnoreCase(detail.getIsrc())) return detail;
        }

        List<Track> matches = optional(() -> deezerApi.searchTracks(
                reference.getTitle() + " " + reference.getArtist().getName(), 5), List.of());
        String referenceKey = RecommendationRanker.songKey(reference);
        for (Track match : matches) {
            if (referenceKey.isEmpty() || !referenceKey.equals(RecommendationRanker.songKey(match))) continue;
            if (isrc == null || isrc.isBlank() || match.getIsrc() == null || match.getIsrc().isBlank()
                    || isrc.equalsIgnoreCase(match.getIsrc())) {
                return match;
            }
        }
        return reference;
    }

    private List<String> getReferenceGenres(Track reference, Track catalogTrack) {
        String catalogIsrc = catalogTrack.getIsrc();
        String isrc = catalogIsrc == null || catalogIsrc.isBlank() ? reference.getIsrc() : catalogIsrc;
        List<String> recordingGenres = List.of();
        if (musicBrainzApi != null && isrc != null && !isrc.isBlank()) {
            recordingGenres = RecommendationRanker.primaryGenres(
                    optional(() -> musicBrainzApi.fetchRecordingGenres(isrc), List.of()));
        }
        if (recordingGenres.isEmpty()) recordingGenres = RecommendationRanker.primaryGenres(reference.getGenres());
        if (recordingGenres.isEmpty()) recordingGenres = RecommendationRanker.primaryGenres(catalogTrack.getGenres());
        if (deezerApi != null && isNumericId(catalogTrack.getDeezerAlbumId())) {
            List<String> albumGenres = optional(() -> deezerApi.getAlbumGenres(catalogTrack.getDeezerAlbumId()), List.of());
            List<String> primaryAlbumGenres = RecommendationRanker.primaryGenres(albumGenres);
            if (recordingGenres.isEmpty() && !primaryAlbumGenres.isEmpty()) return primaryAlbumGenres;
            List<String> supportedGenres = new ArrayList<>(recordingGenres);
            for (String genre : primaryAlbumGenres) {
                if (!supportedGenres.contains(genre) && RecommendationRanker.affinity(recordingGenres, List.of(genre)) >= 2) {
                    supportedGenres.add(genre);
                }
            }
            if (!supportedGenres.isEmpty()) return supportedGenres;
        }
        if (!recordingGenres.isEmpty()) return recordingGenres;
        Artist artist = reference.getArtist();
        if (artist.getGenres() != null && !artist.getGenres().isEmpty()) return artist.getGenres();
        if (musicBrainzApi == null) return List.of();
        return optional(() -> musicBrainzApi.fetchArtistGenres(artist.getName()), List.of());
    }

    private String findCatalogGenre(Map<String, String> catalog, List<String> referenceGenres,
                                    int minimumAffinity, int maximumAffinity) {
        String bestId = "";
        int bestAffinity = minimumAffinity - 1;
        for (Map.Entry<String, String> entry : catalog.entrySet()) {
            int affinity = RecommendationRanker.affinity(referenceGenres, List.of(entry.getValue()));
            if (affinity > bestAffinity && affinity <= maximumAffinity) {
                bestAffinity = affinity;
                bestId = entry.getKey();
            }
        }
        return bestId;
    }

    private List<Track> getPeerTracks(Track reference, boolean additionalBatch) {
        if (deezerApi == null) return List.of();
        String artistId = reference.getArtist().getId();
        if (!isNumericId(artistId)) artistId = deezerApi.resolveArtistId(reference.getArtist().getName());
        if (!isNumericId(artistId)) return List.of();

        String catalogArtistId = artistId;
        List<Artist> relatedArtists = optional(() -> deezerApi.getRelatedArtists(catalogArtistId), List.of());
        int explorationPoolSize = additionalBatch ? 18 : 12;
        List<Artist> peers = new ArrayList<>(relatedArtists.subList(0, Math.min(explorationPoolSize, relatedArtists.size())));
        int closestPeers = Math.min(additionalBatch ? 4 : 3, peers.size());
        Collections.shuffle(peers.subList(closestPeers, peers.size()));
        List<Track> tracks = new ArrayList<>();
        int peerLimit = additionalBatch ? 10 : 5;
        int tracksPerPeer = additionalBatch ? 10 : 6;
        for (int i = 0; i < Math.min(peerLimit, peers.size()); i++) {
            Artist peer = peers.get(i);
            tracks.addAll(optional(() -> deezerApi.getArtistTopTracks(peer.getId(), tracksPerPeer), List.of()));
        }
        int ownTrackLimit = additionalBatch ? 10 : 5;
        tracks.addAll(optional(() -> deezerApi.getArtistTopTracks(catalogArtistId, ownTrackLimit), List.of()));
        return tracks;
    }

    private boolean needsMoreTracks(List<Track> candidates, List<String> genres, int artistLimit,
                                    GenreProfile profile, Set<String> subgenrePlaylistIds) {
        return needsMoreTracks(candidates, artistLimit, RecommendationRanker.TOP_COUNT,
                track -> profile.match(track.getGenres(), subgenrePlaylistIds.contains(track.getId())) >= 1
                        || RecommendationRanker.affinity(genres, track.getGenres()) >= 1);
    }

    private boolean needsDiverseTracks(List<Track> candidates, List<String> genres, GenreProfile profile,
                                       Set<String> subgenrePlaylistIds, Map<String, Integer> shownArtists) {
        return needsMoreTracks(candidates, 1, RecommendationRanker.TOP_COUNT,
                track -> !shownArtists.containsKey(RecommendationRanker.artistKey(track))
                        && (profile.match(track.getGenres(), subgenrePlaylistIds.contains(track.getId())) >= 1
                        || RecommendationRanker.affinity(genres, track.getGenres()) >= 1));
    }

    private boolean needsMoreTracks(List<Track> candidates, int artistLimit, int target, Predicate<Track> matches) {
        Set<String> seen = new HashSet<>();
        Map<String, Integer> artistCounts = new HashMap<>();
        int count = 0;
        for (Track candidate : candidates) {
            if (!matches.test(candidate)) continue;
            Set<String> keys = RecommendationRanker.keys(candidate);
            if (!Collections.disjoint(seen, keys)) continue;
            String artist = RecommendationRanker.artistKey(candidate);
            int tracksByArtist = artistCounts.getOrDefault(artist, 0);
            if (tracksByArtist >= artistLimit) continue;
            seen.addAll(keys);
            artistCounts.put(artist, tracksByArtist + 1);
            if (++count >= target) return false;
        }
        return true;
    }

    private void addCandidates(List<Track> candidates, List<Track> tracks, Set<String> excluded) {
        List<Track> eligible = new ArrayList<>();
        for (Track track : tracks) {
            if (Collections.disjoint(excluded, RecommendationRanker.keys(track))) eligible.add(track);
        }
        addAlbumGenres(eligible);
        candidates.addAll(eligible);
    }

    private void addAlbumGenres(List<Track> candidates) {
        if (deezerApi == null) return;
        Map<String, CompletableFuture<List<String>>> albumGenres = new LinkedHashMap<>();
        for (Track candidate : candidates) {
            if (candidate.getGenres() != null && !candidate.getGenres().isEmpty()) continue;
            String albumId = candidate.getDeezerAlbumId();
            if (!isNumericId(albumId)) continue;
            if (!albumGenres.containsKey(albumId) && albumGenres.size() < MAX_ALBUM_LOOKUPS) {
                albumGenres.put(albumId, CompletableFuture.supplyAsync(
                        () -> optional(() -> deezerApi.getAlbumGenres(albumId), List.of()), CATALOG_REQUESTS));
            }
        }
        for (Track candidate : candidates) {
            if (candidate.getGenres() != null && !candidate.getGenres().isEmpty()) continue;
            CompletableFuture<List<String>> genres = albumGenres.get(candidate.getDeezerAlbumId());
            if (genres != null) candidate.setGenres(genres.join());
        }
    }

    private static boolean isNumericId(String id) {
        return id != null && id.matches("\\d+");
    }

    private static <T> T optional(CatalogQuery<T> query, T fallback) {
        try {
            return query.get();
        } catch (APIClientException ignored) {
            return fallback;
        }
    }

    @FunctionalInterface
    private interface CatalogQuery<T> {
        T get() throws APIClientException;
    }
}
