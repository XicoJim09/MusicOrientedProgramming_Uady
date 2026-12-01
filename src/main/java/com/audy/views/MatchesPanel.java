package com.audy.views;

import com.audy.models.Track;
import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.net.*;
import java.util.List;
import java.util.concurrent.*;
import java.util.function.Consumer;

/** Search results screen based on AUDY's approved mockup. */
public class MatchesPanel extends JPanel {
    private static final Color INK = new Color(25, 25, 25);
    private static final Color MUTED = new Color(105, 105, 105);
    private static final Color LINE = new Color(225, 225, 225);
    private static final ExecutorService IMAGES = Executors.newFixedThreadPool(3, job -> {
        Thread t = new Thread(job, "audy-artwork");
        t.setDaemon(true);
        return t;
    });
    private final JPanel results = new JPanel();
    private final JLabel subtitle = label("", 12, MUTED);
    private final JTextField queryField = new JTextField();
    private Consumer<String> onSearch;
    private Consumer<Track> onTrackSelected;
    private Runnable onBackHome;

    public MatchesPanel() {
        setBackground(Color.WHITE);
        setLayout(new BorderLayout());
        JPanel header = new JPanel(new FlowLayout(FlowLayout.LEFT, 18, 12));
        header.setBackground(Color.WHITE);
        header.add(label("AUDY", 29, INK, true));
        header.add(label("ENCUENTRA TU SIGUIENTE CANCIÓN", 10, MUTED));
        header.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, LINE));
        add(header, BorderLayout.NORTH);

        JPanel body = new JPanel(new BorderLayout());
        body.setBackground(Color.WHITE);
        body.setBorder(BorderFactory.createEmptyBorder(14, 28, 14, 28));
        JButton back = new JButton("← Inicio");
        back.setFont(new Font("SansSerif", Font.PLAIN, 12));
        back.setForeground(MUTED);
        back.setBorder(BorderFactory.createEmptyBorder(8, 0, 8, 0));
        back.setContentAreaFilled(false);
        back.setBorderPainted(false);
        back.addActionListener(e -> goHome());
        JPanel nav = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        nav.setBackground(Color.WHITE);
        nav.add(back);
        body.add(nav, BorderLayout.NORTH);

        JPanel columns = new JPanel(new GridLayout(1, 2, 36, 0));
        columns.setBackground(Color.WHITE);
        columns.setBorder(BorderFactory.createEmptyBorder(36, 42, 0, 14));
        JPanel intro = new JPanel();
        intro.setBackground(Color.WHITE);
        intro.setLayout(new BoxLayout(intro, BoxLayout.Y_AXIS));
        intro.add(left(label("<html>Todo empieza<br>con una canción.</html>", 28, INK, true)));
        intro.add(Box.createVerticalStrut(16));
        intro.add(left(label("Encuentra la que tienes en mente.", 13, MUTED)));
        intro.add(Box.createVerticalStrut(22));
        queryField.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(LINE),
                BorderFactory.createEmptyBorder(10, 12, 10, 12)));
        queryField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        queryField.setFont(new Font("SansSerif", Font.PLAIN, 14));
        queryField.setForeground(INK);
        queryField.setBackground(Color.WHITE);
        queryField.getAccessibleContext().setAccessibleName("Buscar canción");
        queryField.addActionListener(e -> {
            String query = queryField.getText().trim();
            if (!query.isEmpty() && onSearch != null) onSearch.accept(query);
        });
        intro.add(left(queryField));
        columns.add(intro);

        JPanel right = new JPanel(new BorderLayout());
        right.setBackground(Color.WHITE);
        JPanel heading = new JPanel();
        heading.setBackground(Color.WHITE);
        heading.setLayout(new BoxLayout(heading, BoxLayout.Y_AXIS));
        heading.add(left(label("Coincidencias", 25, INK, true)));
        heading.add(Box.createVerticalStrut(8));
        heading.add(left(subtitle));
        heading.add(Box.createVerticalStrut(20));
        heading.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, INK));
        right.add(heading, BorderLayout.NORTH);
        results.setBackground(Color.WHITE);
        results.setLayout(new BoxLayout(results, BoxLayout.Y_AXIS));
        JScrollPane scroll = new JScrollPane(results);
        scroll.setBorder(null);
        scroll.getViewport().setBackground(Color.WHITE);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        right.add(scroll, BorderLayout.CENTER);
        columns.add(right);
        body.add(columns, BorderLayout.CENTER);
        add(body, BorderLayout.CENTER);
        JLabel footer = label("AUDY / Descubre tu próxima canción.", 11, MUTED);
        footer.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, LINE),
                BorderFactory.createEmptyBorder(12, 28, 12, 28)));
        add(footer, BorderLayout.SOUTH);
    }

    private static JLabel label(String text, int size, Color color) {
        return label(text, size, color, false);
    }
    private static JLabel label(String text, int size, Color color, boolean bold) {
        JLabel label = new JLabel(text);
        label.setFont(new Font("SansSerif", bold ? Font.BOLD : Font.PLAIN, size));
        label.setForeground(color);
        return label;
    }
    private static <T extends JComponent> T left(T component) {
        component.setAlignmentX(Component.LEFT_ALIGNMENT);
        return component;
    }
    public void setOnSearch(Consumer<String> handler) { onSearch = handler; }
    public void setOnTrackSelected(Consumer<Track> handler) { onTrackSelected = handler; }
    public void setOnBackHome(Runnable handler) { onBackHome = handler; }

    public void setResults(List<Track> tracks, String query) {
        results.removeAll();
        String value = query == null ? "" : query;
        subtitle.setText("Resultados para “" + value + "”");
        queryField.setText(value);
        if (tracks == null || tracks.isEmpty()) results.add(emptyState());
        else for (Track track : tracks) results.add(row(track));
        results.revalidate();
        results.repaint();
    }

    private JPanel row(Track track) {
        return trackRow(track, onTrackSelected);
    }

    static JPanel trackRow(Track track, Consumer<Track> onTrackSelected) {
        JPanel row = new JPanel(new BorderLayout(13, 0));
        row.setBackground(Color.WHITE);
        row.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, LINE),
                BorderFactory.createEmptyBorder(9, 10, 9, 10)));
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 71));
        row.setPreferredSize(new Dimension(320, 71));
        row.add(cover(track, 48), BorderLayout.WEST);
        JPanel info = new JPanel();
        info.setBackground(Color.WHITE);
        info.setLayout(new BoxLayout(info, BoxLayout.Y_AXIS));
        JLabel name = label(track.getTitle(), 13, INK);
        JLabel artist = label(track.getArtist() == null ? "" : track.getArtist().getName(), 11, MUTED);
        info.add(Box.createVerticalGlue());
        info.add(name);
        info.add(Box.createVerticalStrut(3));
        info.add(artist);
        info.add(Box.createVerticalGlue());
        row.add(info, BorderLayout.CENTER);
        JLabel arrow = label("↗", 20, INK);
        row.add(arrow, BorderLayout.EAST);
        MouseAdapter click = new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (onTrackSelected != null) onTrackSelected.accept(track);
            }
            @Override public void mouseEntered(MouseEvent e) {
                row.setBackground(new Color(247, 247, 247));
                info.setBackground(new Color(247, 247, 247));
            }
            @Override public void mouseExited(MouseEvent e) {
                row.setBackground(Color.WHITE);
                info.setBackground(Color.WHITE);
            }
        };
        for (Component c : new Component[]{row, row.getComponent(0), info, name, artist, arrow}) {
            c.addMouseListener(click);
            c.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }
        return row;
    }

    static JLabel cover(Track track, int size) {
        return cover(track, size, null);
    }

    static JLabel cover(Track track, int size, Runnable ready) {
        JLabel image = new JLabel();
        image.setOpaque(true);
        image.setBackground(new Color(245,245,245));
        Dimension square = new Dimension(size,size);
        image.setPreferredSize(square);
        image.setMaximumSize(square);
        loadArtwork(track.getCoverImage(), image, size, ready);
        return image;
    }

    private static void loadArtwork(String url, JLabel target, int size, Runnable ready) {
        if (url == null || !url.startsWith("https://")) {
            if (ready != null) SwingUtilities.invokeLater(ready);
            return;
        }
        IMAGES.execute(() -> {
            try {
                HttpURLConnection connection = (HttpURLConnection) URI.create(url).toURL().openConnection();
                connection.setConnectTimeout(3000);
                connection.setReadTimeout(4000);
                BufferedImage art;
                try (java.io.InputStream stream = connection.getInputStream()) {
                    art = ImageIO.read(stream);
                } finally {
                    connection.disconnect();
                }
                if (art != null) {
                    Image scaled = art.getScaledInstance(size, size, Image.SCALE_SMOOTH);
                    SwingUtilities.invokeLater(() -> {
                        
                        target.setIcon(new ImageIcon(scaled));
                    });
                }
            } catch (Exception ignored) {
                // Leave the neutral tile when artwork is unavailable.
            } finally {
                if (ready != null) SwingUtilities.invokeLater(ready);
            }
        });
    }

    private JPanel emptyState() {
        JPanel empty = new JPanel();
        empty.setBackground(Color.WHITE);
        empty.setBorder(BorderFactory.createEmptyBorder(36, 0, 0, 0));
        empty.setLayout(new BoxLayout(empty, BoxLayout.Y_AXIS));
        empty.add(left(label("No encontramos canciones.", 20, INK)));
        empty.add(Box.createVerticalStrut(16));
        empty.add(left(label("Prueba con otra canción.", 13, MUTED)));
        empty.add(Box.createVerticalStrut(24));
        JButton home = new JButton("Volver al inicio");
        home.setUI(new javax.swing.plaf.basic.BasicButtonUI());
        home.setOpaque(true);
        home.setBorder(BorderFactory.createEmptyBorder(10, 24, 10, 24));
        home.setBackground(INK);
        home.setForeground(Color.WHITE);
        home.addActionListener(e -> goHome());
        empty.add(left(home));
        return empty;
    }
    private void goHome() {
        if (onBackHome != null) onBackHome.run();
    }
}
