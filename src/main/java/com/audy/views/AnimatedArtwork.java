package com.audy.views;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.event.HierarchyEvent;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/** Artwork shown on Home and while the current operation is loading. */
final class AnimatedArtwork extends JComponent {
    private static final long STEP_MS = 2800;
    private static final int[] CATEGORY = {0,1,2,0,1,2,0};
    private static final List<List<BufferedImage>> decks = List.of(
        readDeck("tendencias"), readDeck("iconicos"), readDeck("visuales"));
    private static final int[] cursor = new int[3];
    private static final BufferedImage[] visible = new BufferedImage[7];
    private static int slot;

    private static List<BufferedImage> readDeck(String category) {
        List<BufferedImage> images = new ArrayList<>();
        for (int number = 1; number <= 20; number++) {
            String resource = String.format(java.util.Locale.ROOT, "/audy/%s/%02d.jpg", category, number);
            try (InputStream in = AnimatedArtwork.class.getResourceAsStream(resource)) {
                if (in != null) {
                    BufferedImage image = ImageIO.read(in);
                    if (image != null) images.add(image);
                }
            } catch (IOException ignored) { /* Continue with available covers. */ }
        }
        java.util.Collections.shuffle(images);
        return images;
    }

    private static void replace(int position) {
        int group = CATEGORY[position];
        List<BufferedImage> deck = decks.get(group);
        if (!deck.isEmpty()) {
            visible[position] = deck.get(cursor[group]);
            cursor[group] = (cursor[group] + 1) % deck.size();
        }
    }

    static {
        for (int i=0; i<7; i++) replace(i);
        TrendingArtwork.start(images -> {
            List<BufferedImage> trends = decks.get(0);
            trends.clear();
            java.util.Collections.shuffle(images);
            trends.addAll(images);
            cursor[0] = 0;
            for (int i=0; i<7; i++) if (CATEGORY[i]==0) replace(i);
        });
    }

    private final String ringText;
    private final boolean disc;
    private final Timer timer;
    private BufferedImage[] previous, current;
    private long start, step = -1, milliseconds;

    AnimatedArtwork(String name, int width, int height) {
        disc = !name.equals("inicio");
        ringText = switch (name) {
            case "11" -> "BUSCANDO CANCIONES";
            case "12" -> "BUSCANDO RECOMENDACIONES";
            default -> "CARGANDO CANCIÓN";
        };

        Dimension size = new Dimension(width, height);
        setPreferredSize(size);
        setMaximumSize(size);
        setAlignmentX(CENTER_ALIGNMENT);
        timer = new Timer(40, e -> tick());
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) == 0) return;
            if (isShowing()) {
                start = System.nanoTime();
                step = -1;
                tick();
                timer.start();
            } else timer.stop();
        });
    }

    private void tick() {
        milliseconds = (System.nanoTime() - start) / 1_000_000;
        long next = milliseconds / STEP_MS;
        if (next != step) {
            step = next;
            nextImage = null;
            previous = visible.clone();
            replace(slot);
            slot = (slot + 1) % visible.length;
            current = visible.clone();
        }
        repaint();
    }

    private void collage(Graphics2D g, int w, int h, long offset) {
        g.setColor(Color.WHITE);
        g.fillRect(0,0,w,h);
        BufferedImage[] covers = offset == step ? previous : current;
        // Position each sleeve by its center. Oversized edges extend beyond the frame.
        double[][] sleeves = {
            {.10,.26,.88,-19}, {.38,.16,.95,13}, {.72,.24,.96,-10},
            {.98,.42,.99,18}, {.15,.93,.97,12}, {.47,.78,1.04,-15}, {.78,.92,.91,10}
        };
        for (int i=0;i<sleeves.length;i++) {
            double[] sleeve = sleeves[i];
            Graphics2D layer = (Graphics2D)g.create();
            int side=(int)((disc ? h*.57 : h*1.14)*sleeve[2]);
            layer.translate(w*sleeve[0],h*sleeve[1]);
            layer.rotate(Math.toRadians(sleeve[3]));
            layer.drawImage(covers[i], -side/2,-side/2,side,side,null);
            layer.dispose();
        }
    }

    private BufferedImage nextImage;
    private long nextOffset = -1;

    private BufferedImage nextFrame(int w, int h, long offset) {
        if (nextImage == null || nextOffset != offset || nextImage.getWidth()!=w || nextImage.getHeight()!=h) {
            nextImage = new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
            Graphics2D canvas = nextImage.createGraphics();
            canvas.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            collage(canvas,w,h,offset);
            canvas.dispose();
            nextOffset=offset;
        }
        return nextImage;
    }

    private void ring(Graphics2D g, int w, int h) {
        String words = (ringText + "   ·   ").repeat(2);
        g.setFont(new Font("SansSerif",Font.PLAIN,8));
        g.setColor(Color.DARK_GRAY);
        double radius=Math.min(w,h)*.45;
        for (int i=0;i<words.length();i++) {
            double angle=2*Math.PI*i/words.length();
            Graphics2D letter=(Graphics2D)g.create();
            letter.translate(w/2.0,h/2.0);
            letter.rotate(angle);
            letter.drawString(words.substring(i,i+1),0,(int)-radius);
            letter.dispose();
        }
    }

    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            int w = getWidth(), h = getHeight();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(Color.WHITE);
            g.fillRect(0,0,w,h);
            if (current == null) return;
            float mix = Math.min(1f, (milliseconds % STEP_MS) / 700f);
            if (disc) {
                ring(g,w,h);
                int d = (int)(Math.min(w,h) * .69);
                int x = (w-d)/2, y = (h-d)/2;
                g.clip(new Ellipse2D.Double(x,y,d,d));
                g.rotate(milliseconds * Math.PI / 3000, w/2.0,h/2.0);
                g.translate(x,y);
                collage(g,d,d,step);
                g.setComposite(AlphaComposite.SrcOver.derive(mix));
                g.drawImage(nextFrame(d,d,step+1),0,0,null);
                g.translate(-x,-y);
                g.setComposite(AlphaComposite.SrcOver);
                g.setColor(Color.WHITE);
                g.fillOval(w/2-7,h/2-7,14,14);
            } else {
                collage(g,w,h,step);
                g.setComposite(AlphaComposite.SrcOver.derive(mix));
                g.drawImage(nextFrame(w,h,step+1),0,0,null);
                g.setComposite(AlphaComposite.SrcOver);
                g.setColor(new Color(0,0,0,85));
                g.fillRect(0,0,w,h);
                g.setFont(new Font("SansSerif",Font.BOLD,(int)(h*.75)));
                g.setColor(Color.WHITE);
                FontMetrics fm=g.getFontMetrics();
                g.drawString("AUDY",(w-fm.stringWidth("AUDY"))/2,(h+fm.getAscent()-fm.getDescent())/2);
            }
        } finally { g.dispose(); }
    }
}
