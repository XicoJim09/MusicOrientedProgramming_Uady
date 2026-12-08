package com.audy.services;

import com.audy.models.Track;

import java.text.Normalizer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;
import java.util.regex.Pattern;

final class RecommendationRanker {
    static final int TOP_COUNT = 10;
    static final int SUBGENRE_TARGET = 7;
    static final int FAMILY_TARGET = TOP_COUNT - SUBGENRE_TARGET;
    static final int FAMILY_MATCH = 1;
    static final int PLAYLIST_MATCH = 2;
    private static final int EXACT_MATCH = 3;
    private static final int RECENT_LISTS = 3;
    private static final int POPULARITY_VARIATION = 15;
    private static final Pattern DIACRITICS = Pattern.compile("\\p{M}+");
    private static final Pattern SEPARATORS = Pattern.compile("[^\\p{L}\\p{N}]+");
    private final Deque<Set<String>> history = new ArrayDeque<>();

    synchronized List<Track> rank(Track reference, List<String> referenceGenres,
                                  List<Track> candidates, Set<Track> genreCandidates, GenreProfile profile,
                                  Set<String> subgenrePlaylistIds, Map<String, Integer> shownArtists,
                                  boolean additionalBatch) {
        Map<String, Integer> lastShown = new HashMap<>();
        int batchPosition = 0;
        for (Set<String> batch : history) {
            batchPosition++;
            for (String key : batch) lastShown.put(key, batchPosition);
        }

        ThreadLocalRandom random = ThreadLocalRandom.current();
        List<ScoredTrack> ranked = new ArrayList<>();
        for (Track track : candidates) {
            Set<String> trackKeys = keys(track);
            int recency = 0;
            for (String key : trackKeys) recency = Math.max(recency, lastShown.getOrDefault(key, 0));
            int popularityDistance = Math.abs(track.getPopularity() - reference.getPopularity());
            int match = profile.match(track.getGenres(), subgenrePlaylistIds.contains(track.getId()));
            int affinity = affinity(referenceGenres, track.getGenres());
            if (match >= FAMILY_MATCH) affinity = Math.max(affinity, 2);
            ranked.add(new ScoredTrack(track, trackKeys, affinity, match, genreCandidates.contains(track),
                    withinPopularityRange(reference.getPopularity(), track.getPopularity()), recency,
                    popularityDistance + random.nextInt(POPULARITY_VARIATION)));
        }
        Comparator<ScoredTrack> bySubgenre = Comparator.comparingInt((ScoredTrack item) -> item.subgenreMatch).reversed();
        ranked.sort(bySubgenre
                .thenComparing(Comparator.comparingInt((ScoredTrack item) -> Math.min(item.affinity, 2)).reversed())
                .thenComparingInt(item -> shownArtists.getOrDefault(item.artist, 0))
                .thenComparing(item -> !item.fromGenreCatalog)
                .thenComparing(item -> !item.withinRange)
                .thenComparingInt(item -> lastShown.getOrDefault("artist:" + item.artist, 0))
                .thenComparingInt(item -> item.recency)
                .thenComparing(Comparator.comparingInt((ScoredTrack item) -> item.affinity).reversed())
                .thenComparingInt(item -> item.popularityDistance));

        List<ScoredTrack> result = new ArrayList<>();
        Set<String> selected = new HashSet<>();
        Map<String, Integer> artistCounts = new HashMap<>();
        Predicate<ScoredTrack> newArtist = item -> !shownArtists.containsKey(item.artist);
        Predicate<ScoredTrack> compatible = item -> item.affinity >= 1;
        if (profile.hasBroaderGenre()) {
            select(ranked, result, selected, artistCounts, newArtist.and(item -> item.subgenreMatch >= PLAYLIST_MATCH),
                    1, SUBGENRE_TARGET);
            select(ranked, result, selected, artistCounts, newArtist.and(item -> item.subgenreMatch == FAMILY_MATCH),
                    1, result.size() + FAMILY_TARGET);
        }
        select(ranked, result, selected, artistCounts, compatible.and(newArtist), 1, TOP_COUNT);
        for (int artistLimit = 1; artistLimit <= TOP_COUNT && result.size() < TOP_COUNT; artistLimit++) {
            select(ranked, result, selected, artistCounts, compatible, artistLimit, TOP_COUNT);
        }
        if (!additionalBatch) {
            for (int artistLimit = 1; artistLimit <= TOP_COUNT && result.size() < TOP_COUNT; artistLimit++) {
                select(ranked, result, selected, artistCounts, item -> true, artistLimit, TOP_COUNT);
            }
        }
        if (!profile.subgenre.isEmpty()) result.sort(bySubgenre);

        if (!result.isEmpty()) {
            Set<String> batch = new HashSet<>(selected);
            for (ScoredTrack item : result) batch.add("artist:" + item.artist);
            history.addLast(Set.copyOf(batch));
            if (history.size() > RECENT_LISTS) history.removeFirst();
        }
        List<Track> tracks = new ArrayList<>(result.size());
        for (ScoredTrack item : result) tracks.add(item.track);
        return tracks;
    }

    private void select(List<ScoredTrack> ranked, List<ScoredTrack> result, Set<String> selected,
                        Map<String, Integer> artistCounts, Predicate<ScoredTrack> matches, int artistLimit, int limit) {
        for (ScoredTrack item : ranked) {
            if (result.size() == limit) return;
            if (!matches.test(item) || !Collections.disjoint(selected, item.keys)) continue;
            int count = artistCounts.getOrDefault(item.artist, 0);
            if (count >= artistLimit) continue;

            result.add(item);
            selected.addAll(item.keys);
            artistCounts.put(item.artist, count + 1);
        }
    }

    static int affinity(List<String> reference, List<String> candidate) {
        if (reference == null || reference.isEmpty()) return 2;
        if (candidate == null || candidate.isEmpty()) return 0;
        int best = -1;
        for (String referenceGenre : reference) {
            String seed = canonicalGenre(referenceGenre);
            if (seed.isEmpty()) continue;
            for (int i = 0; i < candidate.size(); i++) {
                String genre = canonicalGenre(candidate.get(i));
                if (genre.isEmpty()) continue;
                if (sameGenre(seed, genre)) {
                    if (i == 0) return 3;
                    best = Math.max(best, 2);
                }
                String seedFamily = family(seed);
                String candidateFamily = family(genre);
                if (seedFamily.equals(candidateFamily) || isBroaderGenre(seed, genre)
                        || isBroaderGenre(genre, seed)) best = Math.max(best, 2);
                else if (neighboringFamilies(seedFamily, candidateFamily)) best = Math.max(best, 1);
            }
        }
        return best;
    }

    static List<String> primaryGenres(List<String> genres) {
        if (genres == null || genres.isEmpty()) return List.of();
        String firstLabel = genres.get(0);
        List<String> primary = List.of(firstLabel);
        String primaryLabel = canonicalGenre(firstLabel);
        List<String> result = new ArrayList<>();
        for (String genre : genres) {
            if (containsGenre(canonicalGenre(genre), primaryLabel) || affinity(primary, List.of(genre)) >= 2) {
                result.add(genre);
            }
        }
        return result;
    }

    static GenreProfile genreProfile(List<String> genres, List<Track> candidates) {
        if (genres.isEmpty()) return new GenreProfile("", "");
        String primary = canonicalGenre(genres.get(0));
        String subgenre = primary;
        String broader = "";
        if (normalize(genres.get(0)).equals(primary)) {
            for (String label : genres) {
                String genre = canonicalGenre(label);
                if (!sameGenre(primary, genre) && (containsGenre(genre, primary) || isBroaderGenre(primary, genre))) {
                    subgenre = genre;
                    broader = primary;
                    break;
                }
            }
        }

        if (broader.isEmpty()) broader = closestBroaderGenre(subgenre, genres);
        if (broader.isEmpty()) {
            for (Track candidate : candidates) {
                String observed = closestBroaderGenre(subgenre, candidate.getGenres());
                if (observed.length() > broader.length()) broader = observed;
            }
        }
        if (broader.isEmpty() && !family(subgenre).equals(subgenre)) broader = family(subgenre);
        return subgenre.contains(" ") || !broader.isEmpty() ? new GenreProfile(subgenre, broader)
                : new GenreProfile("", "");
    }

    private static String closestBroaderGenre(String subgenre, List<String> labels) {
        String broader = "";
        if (labels == null) return broader;
        for (String label : labels) {
            String genre = canonicalGenre(label);
            if (isBroaderGenre(genre, subgenre) && genre.length() > broader.length()) broader = genre;
        }
        return broader;
    }

    private static boolean isBroaderGenre(String broader, String specific) {
        if (broader.isEmpty() || sameGenre(broader, specific)) return false;
        String knownFamily = family(specific);
        if (broader.equals(knownFamily) || specific.startsWith(broader + " ")) return true;
        if (!broader.contains(" ") && !specific.equals(knownFamily) && !family(broader).equals(knownFamily)) return false;
        return containsGenre(specific, broader);
    }

    private static boolean containsGenre(String label, String genre) {
        return !genre.isEmpty() && (" " + label + " ").contains(" " + genre + " ");
    }

    private static boolean sameGenre(String first, String second) {
        if (first.equals(second)) return true;
        if (first.length() != second.length() || !first.contains(" ") || !second.contains(" ")) return false;
        List<String> firstWords = List.of(first.split(" "));
        List<String> secondWords = List.of(second.split(" "));
        return firstWords.size() == secondWords.size() && firstWords.containsAll(secondWords)
                && secondWords.containsAll(firstWords);
    }

    private static String canonicalGenre(String label) {
        String genre = normalize(label);
        if (List.of("alternativo", "alternative", "alternative rock", "rock alternativo").contains(genre)) {
            return "alternative";
        }
        return genre;
    }

    private static String family(String genre) {
        String words = " " + genre + " ";
        if (words.contains(" country ") || genre.equals("americana") || genre.equals("bluegrass")) return "country";
        if (words.contains(" folk ")) return "folk";
        boolean alternative = words.contains(" alternative ") || words.contains(" alt ") || words.contains(" indie ");
        if (genre.equals("alternative") || (alternative && (words.contains(" rock ") || words.contains(" pop ")))) {
            return "alternative";
        }
        if (genre.endsWith("pop")) return "pop";
        for (String base : List.of("metal", "rock", "pop", "jazz", "blues", "reggae")) {
            if (words.contains(" " + base + " ")) return base;
        }
        return genre;
    }

    static final class GenreProfile {
        final String subgenre;
        final String broaderGenre;

        GenreProfile(String subgenre, String broaderGenre) {
            this.subgenre = subgenre;
            this.broaderGenre = broaderGenre;
        }

        boolean hasBroaderGenre() {
            return !broaderGenre.isEmpty();
        }

        int match(List<String> labels, boolean fromPlaylist) {
            if (labels == null || labels.isEmpty()) return fromPlaylist ? PLAYLIST_MATCH : 0;
            if (subgenre.isEmpty()) return 0;
            boolean related = false;
            for (String label : labels) {
                String genre = canonicalGenre(label);
                if (sameGenre(subgenre, genre) || containsGenre(genre, subgenre)) return EXACT_MATCH;
                if (hasBroaderGenre()) {
                    if (sameGenre(broaderGenre, genre) || isBroaderGenre(broaderGenre, genre)) related = true;
                } else if (isBroaderGenre(genre, subgenre)) {
                    related = true;
                }
            }
            if (!related) return 0;
            return fromPlaylist ? PLAYLIST_MATCH : FAMILY_MATCH;
        }
    }

    private static boolean neighboringFamilies(String first, String second) {
        return (first.equals("country") && second.equals("folk"))
                || (first.equals("folk") && second.equals("country"))
                || (first.equals("rock") && second.equals("metal"))
                || (first.equals("metal") && second.equals("rock"))
                || (first.equals("alternative") && second.equals("rock"))
                || (first.equals("rock") && second.equals("alternative"));
    }

    private static boolean withinPopularityRange(int reference, int candidate) {
        if (reference > 70) return candidate >= 30 && candidate <= 99;
        if (reference >= 30) {
            return candidate >= Math.max(10, reference - 25) && candidate <= Math.min(95, reference + 25);
        }
        return candidate >= 5 && candidate <= 65;
    }

    static Set<String> keys(Track track) {
        Set<String> keys = new LinkedHashSet<>();
        if (track.getIsrc() != null && !track.getIsrc().isBlank()) {
            keys.add("isrc:" + track.getIsrc().replace("-", "").strip().toUpperCase(Locale.ROOT));
        }
        if (track.getId() != null && !track.getId().isBlank()) keys.add("id:" + track.getId());
        String songKey = songKey(track);
        if (!songKey.isEmpty()) keys.add("song:" + songKey);
        return keys;
    }

    static String songKey(Track track) {
        String title = normalize(track.getTitle());
        String artist = artistKey(track);
        return title.isEmpty() || artist.isEmpty() ? "" : artist + "|" + title;
    }

    static String artistKey(Track track) {
        return track.getArtist() == null ? "" : normalize(track.getArtist().getName());
    }

    private static String normalize(String text) {
        if (text == null) return "";
        String normalized = Normalizer.normalize(text.toLowerCase(Locale.ROOT), Normalizer.Form.NFD);
        String withoutDiacritics = DIACRITICS.matcher(normalized).replaceAll("");
        return SEPARATORS.matcher(withoutDiacritics).replaceAll(" ").strip();
    }

    private static final class ScoredTrack {
        final Track track;
        final String artist;
        final Set<String> keys;
        final int affinity;
        final int subgenreMatch;
        final boolean fromGenreCatalog;
        final boolean withinRange;
        final int recency;
        final int popularityDistance;

        ScoredTrack(Track track, Set<String> keys, int affinity, int subgenreMatch, boolean fromGenreCatalog,
                    boolean withinRange, int recency, int popularityDistance) {
            this.track = track;
            this.artist = artistKey(track);
            this.keys = keys;
            this.affinity = affinity;
            this.subgenreMatch = subgenreMatch;
            this.fromGenreCatalog = fromGenreCatalog;
            this.withinRange = withinRange;
            this.recency = recency;
            this.popularityDistance = popularityDistance;
        }
    }
}
