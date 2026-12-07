package com.audy.views;

import com.audy.models.Track;

import javax.swing.*;
import java.awt.*;
import java.util.List;
import java.util.function.Consumer;

/**
 * Displays the reference track and its generated recommendations (RF-08).
 * Shows empty state when no recommendations are found (RF-10).
 */
public class RecommendationsPanel extends JPanel {

    private final JPanel referenceContainer;
    private final JPanel recsContainer;
    private final JLabel basedOn = UIHelper.caption("");
    private final JLabel moreStatus = UIHelper.caption("");
    private final JButton findMoreButton;
    private final JScrollPane scroll;
    private Consumer<Track> onTrackSelected;
    private Runnable onBackHome;
    private Runnable onFindMore;

    public RecommendationsPanel() {
        setBackground(UIHelper.BG_PRIMARY);
        setLayout(new BorderLayout());

        JPanel body = new JPanel(new BorderLayout(24, 12));
        body.setBorder(BorderFactory.createEmptyBorder(16, 36, 16, 36));
        body.setBackground(Color.WHITE);
        JPanel nav = UIHelper.createPanel(Color.WHITE);
        nav.setLayout(new FlowLayout(FlowLayout.LEFT));
        JButton home = UIHelper.createButton("← Inicio", Color.WHITE, UIHelper.TEXT_PRIMARY);
        home.addActionListener(e -> { if (onBackHome != null) onBackHome.run(); });
        nav.add(home);
        body.add(nav, BorderLayout.NORTH);
        referenceContainer = UIHelper.column();
        recsContainer = UIHelper.column();
        JPanel right = new JPanel(new BorderLayout());
        JPanel heading = UIHelper.column();
        heading.add(UIHelper.createLabel("Hechas para seguir escuchando.", UIHelper.HEADING_FONT, UIHelper.TEXT_PRIMARY));
        heading.add(Box.createVerticalStrut(8));
        heading.add(basedOn);
        heading.add(Box.createVerticalStrut(14));
        right.add(heading, BorderLayout.NORTH);
        scroll = new JScrollPane(recsContainer);
        scroll.setBorder(BorderFactory.createMatteBorder(1,0,0,0,UIHelper.BORDER));
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        right.add(scroll);

        findMoreButton = UIHelper.createButton("Buscar más", UIHelper.ACCENT, Color.WHITE);
        findMoreButton.addActionListener(e -> { if (onFindMore != null) onFindMore.run(); });
        JPanel actions = UIHelper.createPanel(UIHelper.BG_PRIMARY);
        actions.setLayout(new BorderLayout(12, 0));
        actions.setBorder(BorderFactory.createEmptyBorder(8, 0, 0, 0));
        actions.add(moreStatus, BorderLayout.CENTER);
        actions.add(findMoreButton, BorderLayout.EAST);
        right.add(actions, BorderLayout.SOUTH);

        body.add(referenceContainer, BorderLayout.WEST);
        body.add(right);
        add(UIHelper.frame(body, true));
    }

    // --- Public API ---

    public void setOnTrackSelected(Consumer<Track> handler) { this.onTrackSelected = handler; }
    public void setOnBackHome(Runnable handler)             { this.onBackHome = handler; }
    public void setOnFindMore(Runnable handler)             { this.onFindMore = handler; }

    public void setFindingMore(boolean finding) {
        findMoreButton.setEnabled(!finding);
        setMoreStatus(finding ? "Buscando más canciones…" : "");
    }

    public void setMoreStatus(String message) {
        moreStatus.setText(message);
    }

    /** Populates the panel with the reference track and its recommendations. */
    public void setData(Track reference, List<Track> recommendations) {
        referenceContainer.removeAll();
        setFindingMore(false);

        basedOn.setText("A partir de " + reference.getTitle());
        referenceContainer.setPreferredSize(new Dimension(230, 300));
        referenceContainer.add(MatchesPanel.cover(reference, 210));
        referenceContainer.add(Box.createVerticalStrut(12));
        referenceContainer.add(UIHelper.caption("TU CANCIÓN DE PARTIDA"));
        referenceContainer.add(UIHelper.createLabel(reference.getTitle(), UIHelper.HEADING_FONT, UIHelper.TEXT_PRIMARY));
        referenceContainer.add(UIHelper.caption(reference.getArtist().getName()));
        referenceContainer.revalidate();
        setRecommendations(recommendations);
    }

    public void setRecommendations(List<Track> recommendations) {
        recsContainer.removeAll();
        if (recommendations == null || recommendations.isEmpty()) {
            recsContainer.add(buildEmptyState());
        } else {
            for (Track track : recommendations) recsContainer.add(MatchesPanel.trackRow(track, onTrackSelected));
        }
        recsContainer.revalidate();
        scroll.getViewport().setViewPosition(new Point());
        repaint();
    }

    // --- Private helpers ---

    private JPanel buildEmptyState() {
        JPanel wrapper = UIHelper.createPanel(UIHelper.BG_PRIMARY);
        wrapper.setLayout(new GridBagLayout());

        JPanel inner = UIHelper.createPanel(UIHelper.BG_PRIMARY);
        inner.setLayout(new BoxLayout(inner, BoxLayout.Y_AXIS));

        JLabel msg = UIHelper.createLabel("Aún no hay recomendaciones.",
                UIHelper.BODY_FONT, UIHelper.TEXT_SECONDARY);
        msg.setAlignmentX(Component.CENTER_ALIGNMENT);

        JButton btn = UIHelper.createButton("Volver al inicio", UIHelper.ACCENT, Color.WHITE);
        btn.setAlignmentX(Component.CENTER_ALIGNMENT);
        btn.addActionListener(e -> { if (onBackHome != null) onBackHome.run(); });

        inner.add(msg);
        inner.add(Box.createVerticalStrut(15));
        inner.add(btn);
        wrapper.add(inner);
        return wrapper;
    }
}
