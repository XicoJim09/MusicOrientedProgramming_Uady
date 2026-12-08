package com.audy.controllers;

import com.audy.api.APIClientException;
import com.audy.models.Track;
import com.audy.services.DiscoveryEngine;
import com.audy.views.MainFrame;
import com.audy.views.RecommendationsPanel;

import javax.swing.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Controller for recommendation operations (RF-05, RF-06, RF-07, RF-08, RF-09).
 * Connects RecommendationsPanel and DetailPanel to DiscoveryEngine.
 */
public class RecommendationController {

    private final MainFrame mainFrame;
    private final DiscoveryEngine engine;
    private final List<Track> shownTracks = new ArrayList<>();
    private Track currentReference;
    private SwingWorker<List<Track>, Void> activeRequest;

    public RecommendationController(MainFrame mainFrame, DiscoveryEngine engine) {
        this.mainFrame = mainFrame;
        this.engine = engine;
        wireListeners();
    }

    private void wireListeners() {
        // RF-09: Track selected from recommendations list → show detail
        mainFrame.getRecommendationsPanel().setOnTrackSelected(this::showDetail);
        mainFrame.getRecommendationsPanel().setOnBackHome(this::goHome);
        mainFrame.getRecommendationsPanel().setOnFindMore(this::findMore);

        // Detail navigation
        mainFrame.getDetailPanel().setOnBack(this::goBackToRecommendations);
        mainFrame.getDetailPanel().setOnBackHome(this::goHome);
    }

    /**
     * RF-05/06/07/08: Generate recommendations from a reference track.
     * Executed asynchronously via SwingWorker to keep the UI responsive (RNF-01).
     */
    public void generateRecommendations(Track referenceTrack) {
        clearRecommendationSession();
        mainFrame.showLoading("12");

        activeRequest = new SwingWorker<List<Track>, Void>() {
            @Override protected List<Track> doInBackground() throws Exception {
                return engine.generateRecommendations(referenceTrack);
            }
            @Override protected void done() {
                if (activeRequest != this) return;
                activeRequest = null;
                try {
                    List<Track> recommendations = get();
                    currentReference = referenceTrack;
                    shownTracks.addAll(recommendations);
                    mainFrame.showRecommendations(referenceTrack, recommendations);
                } catch (Exception ex) {
                    mainFrame.showError(
                            "Recommendation error: " + extractMessage(ex),
                            () -> generateRecommendations(referenceTrack));
                }
            }
        };
        activeRequest.execute();
    }

    private void findMore() {
        if (currentReference == null || activeRequest != null) return;

        Track reference = currentReference;
        List<Track> previouslyShown = List.copyOf(shownTracks);
        RecommendationsPanel panel = mainFrame.getRecommendationsPanel();
        panel.setFindingMore(true);

        activeRequest = new SwingWorker<List<Track>, Void>() {
            @Override protected List<Track> doInBackground() throws Exception {
                return engine.generateMoreRecommendations(reference, previouslyShown);
            }

            @Override protected void done() {
                if (activeRequest != this) return;
                activeRequest = null;
                panel.setFindingMore(false);

                try {
                    List<Track> batch = get();
                    if (batch.isEmpty()) {
                        panel.setMoreStatus("No se encontraron más canciones.");
                        return;
                    }
                    panel.setRecommendations(batch);
                    shownTracks.addAll(batch);
                } catch (Exception ex) {
                    panel.setMoreStatus("No se pudieron cargar. Intenta de nuevo.");
                }
            }
        };
        activeRequest.execute();
    }

    private void clearRecommendationSession() {
        if (activeRequest != null) {
            SwingWorker<List<Track>, Void> request = activeRequest;
            activeRequest = null;
            request.cancel(true);
            mainFrame.getRecommendationsPanel().setFindingMore(false);
        }
        currentReference = null;
        shownTracks.clear();
    }

    // RF-09: Show song detail.
    private void showDetail(Track track) {
        mainFrame.showLoading("13");
        mainFrame.getDetailPanel().prepare(track, () -> mainFrame.showDetail(track));
    }

    private void goBackToRecommendations() {
        mainFrame.showScreen(MainFrame.RECOMMENDATIONS);
    }

    private void goHome() {
        clearRecommendationSession();
        mainFrame.getHomePanel().clearSearch();
        mainFrame.showScreen(MainFrame.HOME);
    }

    private String extractMessage(Exception e) {
        Throwable cause = e.getCause();
        if (cause instanceof APIClientException) return cause.getMessage();
        return e.getMessage() != null ? e.getMessage() : "Unknown error";
    }
}
