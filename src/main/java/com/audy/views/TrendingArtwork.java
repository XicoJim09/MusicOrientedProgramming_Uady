package com.audy.views;

import com.audy.util.JsonParser;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
import java.awt.image.BufferedImage;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Consumer;
import java.util.regex.*;
import java.util.zip.*;

final class TrendingArtwork {
    private static final Path CACHE = Path.of(System.getProperty("user.home"), ".audy", "tendencias.zip");
    private static final String CHART = "https://kworb.net/apple_albums/";
    private static final Pattern ROW = Pattern.compile("<td class=\"mp text\"><div>([^<]+)</div>");
    private static final Pattern DATE = Pattern.compile("Album Chart - (\\d{4}/\\d{2}/\\d{2})");
    private static String key(String s) {
        return s.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", "");
    }
    private static byte[] get(String url) throws IOException {
        URLConnection c = URI.create(url).toURL().openConnection();
        c.setConnectTimeout(4000);
        c.setReadTimeout(6000);
        c.setRequestProperty("User-Agent","AUDY/1.0");
        try (InputStream in = c.getInputStream()) { return in.readAllBytes(); }
    }
    private static byte[] cover(String artist, String title) throws IOException {
        String q = URLEncoder.encode(artist+" "+title,StandardCharsets.UTF_8);
        String json = new String(get("https://api.deezer.com/search/album?limit=12&q="+q),StandardCharsets.UTF_8);
        for (Object item : JsonParser.getArray(JsonParser.parseObject(json),"data")) {
            if (item instanceof Map<?,?> album && album.get("artist") instanceof Map<?,?> act
                    && key(title).equals(key(String.valueOf(album.get("title"))))
                    && key(artist).equals(key(String.valueOf(act.get("name"))))
                    && album.get("cover_medium") instanceof String url && url.startsWith("https://"))
                return get(url);
        }
        return null;
    }
    static void start(Consumer<List<BufferedImage>> publish) {
        Thread worker = new Thread(() -> {
            try { refresh(publish); }
            catch (IOException | RuntimeException ignored) { /* Keep the last usable catalog. */ }
        }, "audy-tendencias");
        worker.setDaemon(true);
        worker.start();
    }
    private static void refresh(Consumer<List<BufferedImage>> publish) throws IOException {
        String previous = "2026/11/29";
        if (Files.isRegularFile(CACHE)) {
            try (ZipFile zip = new ZipFile(CACHE.toFile())) {
                List<BufferedImage> cached = new ArrayList<>();
                for (var entry : Collections.list(zip.entries())) {
                    try (InputStream in = zip.getInputStream(entry)) {
                        BufferedImage im = ImageIO.read(in);
                        if (im != null) cached.add(im);
                    }
                }
                if (cached.size() >= 4) {
                    SwingUtilities.invokeLater(() -> publish.accept(cached));
                    previous = zip.getComment();
                }
            } catch (IOException ignored) { }
        }
        String chart = new String(get(CHART),StandardCharsets.UTF_8);
        Matcher date = DATE.matcher(chart);
        if (!date.find() || date.group(1).equals(previous)) return;
        Set<String> exclude = new HashSet<>();
        try (InputStream in = TrendingArtwork.class.getResourceAsStream("/audy/reservados.txt")) {
            if (in == null) return;
            new String(in.readAllBytes(),StandardCharsets.UTF_8).lines().map(TrendingArtwork::key).forEach(exclude::add);
        }
        Matcher rows = ROW.matcher(chart);
        List<BufferedImage> images = new ArrayList<>();
        Files.createDirectories(CACHE.getParent());
        Path tmp = Files.createTempFile(CACHE.getParent(),"chart",".zip");
        try {
            try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(tmp))) {
                zip.setComment(date.group(1));
                for (int i=0;i<20 && rows.find();i++) {
                    String[] pair = rows.group(1).replace("&amp;","&").replace("&#39;","'").split(" - ",2);
                    if (pair.length!=2 || !exclude.add(key(pair[0]+pair[1]))) continue;
                    try {
                        byte[] bytes = cover(pair[0],pair[1]);
                        if (bytes==null) continue;
                        BufferedImage image = ImageIO.read(new ByteArrayInputStream(bytes));
                        if (image==null) continue;
                        zip.putNextEntry(new ZipEntry(i+".jpg")); zip.write(bytes); zip.closeEntry();
                        images.add(image);
                    } catch (IOException unavailable) { /* Try the following album. */ }
                }
            }
            if (images.size()<4) return;
            Files.move(tmp,CACHE,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);
            SwingUtilities.invokeLater(() -> publish.accept(images));
        } finally { Files.deleteIfExists(tmp); }
    }
}
