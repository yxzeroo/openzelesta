package zelesta.hud.music;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.sun.jna.Platform;
import com.sun.jna.platform.win32.BaseTSD.ULONG_PTR;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.DWORD;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.platform.win32.WinDef.WORD;
import com.sun.jna.platform.win32.WinUser.INPUT;
import com.sun.jna.ptr.IntByReference;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpClient.Redirect;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImage.Format;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import zelesta.hud.Minee;

@Environment(EnvType.CLIENT)
public final class NowPlaying {
    private static final int VK_MEDIA_NEXT_TRACK = 176;
    private static final int VK_MEDIA_PREV_TRACK = 177;
    private static final int VK_MEDIA_PLAY_PAUSE = 179;
    private static final int KEYEVENTF_KEYUP = 2;
    private static final String BROWSER_USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36";
    private static final Map<String, Integer> KNOWN_DURATIONS = new ConcurrentHashMap<>();
    private static final String USER_AGENT = "zelesta/1.0.0 (https://github.com/zelesta)";
    private static final int DURATION_TOLERANCE_SECONDS = 2;
    private static final long REQUEST_TIMEOUT_SECONDS = 3L;
    private static final Pattern SOUNDCLOUD_SUFFIX_PATTERN = Pattern.compile("\\s*[|—-]\\s*[^|—-]*SoundCloud$");
    private static final Pattern STREAM_PREFIX_PATTERN = Pattern.compile("^[▶►]?\\s*(?:(?:Stream|Strumieniuj)\\s+)?");
    private static final Pattern TITLE_BY_ARTIST_PATTERN = Pattern.compile("^(.+?)\\s+(?:by|autora)\\s+(.+)$");
    private static volatile Track track = Track.NONE;
    private static volatile Source source = Source.ANY;
    private static volatile long lastSelectedMillis;
    private static ScheduledExecutorService pollExecutor;
    private static volatile int pollFailures;
    private static volatile Track override;
    private static volatile String sessionOwner;
    private static volatile String currentTitle = "";
    private static volatile String currentArtist = "";
    private static volatile String artworkRequestKey = "";
    private static volatile Identifier latestCover = null;
    private static final Map<String, Identifier> COVER_CACHE = new ConcurrentHashMap<>();
    private static volatile String lyricsTrackKey = "";
    private static volatile List<LyricLine> currentLyrics = null;
    private static volatile long lyricsRequestedMillis;
    private static volatile PositionSample positionSample;
    private static final long MAX_POSITION_DRIFT_MILLIS = 250L;
    private static final long LINE_LINGER_MILLIS = 1200L;
    private static final long MIN_BREAK_MILLIS = 2600L;
    private static final Pattern LRC_TIMESTAMP_PATTERN = Pattern.compile("\\s*\\[(\\d{1,6}):(\\d{1,2})(?:\\.(\\d{1,3}))?\\]");
    private static final long MILLIS_PER_SYLLABLE = 215L;
    private static final long BASE_LINE_MILLIS = 160L;
    private static final double LINE_DURATION_FACTOR = 1.25;
    private static final String VOWELS = "aeiouyàáâãäåæèéêëìíîïòóôõöøùúûüýÿąęóаеёиоуыэюяіїєőű";

    private NowPlaying() {
    }

    public static boolean supported() {
        return Platform.isWindows();
    }

    public static void override(Track nowPlaying) {
        override = nowPlaying;
    }

    public static Track selection(Source source2) {
        if (override != null) {
            return override;
        } else {
            source = source2;
            lastSelectedMillis = System.currentTimeMillis();
            if (supported() && pollExecutor == null) {
                start();
            }

            return track;
        }
    }

    public static int durationSec(Track nowPlaying) {
        if (nowPlaying != null && nowPlaying.present()) {
            String text6 = (nowPlaying.artist() + ":::" + nowPlaying.message()).toLowerCase(Locale.ROOT);
            Integer i = KNOWN_DURATIONS.get(text6);
            return i != null && i > 5 ? i : 180;
        } else {
            return 180;
        }
    }

    public static long getSessionPositionMs() {
        return getSessionPositionMs(track);
    }

    public static long getSessionPositionMs(Track nowPlaying) {
        PositionSample data = positionSample;
        return data != null && nowPlaying != null && data.matches(nowPlaying) ? data.at(nowMillis()) : -1L;
    }

    private static long nowMillis() {
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime());
    }

    private static PositionSample samplePosition(Track track, long l, long sampledAt, PositionSample data) {
        long millis = TimeUnit.SECONDS.toMillis(l);
        boolean playing = track.isPlaying();
        long positionMs = millis;
        if (data != null && data.matches(track) && data.playing() && playing) {
            long l2 = data.at(sampledAt);
            if (millis == data.reportedMs()) {
                positionMs = l2;
            } else {
                if (millis == data.reportedMs() + 1000L) {
                    positionMs = millis + Math.min(250L, (sampledAt - data.sampledAt()) / 2L);
                }

                if (Math.abs(positionMs - l2) <= 250L) {
                    positionMs = l2;
                }
            }
        }

        return new PositionSample(track, millis, positionMs, sampledAt, playing);
    }

    private static synchronized void start() {
        if (pollExecutor == null) {
            pollExecutor = Executors.newSingleThreadScheduledExecutor(action -> {
                Thread thread = new Thread(action, "zelesta Now Playing");
                thread.setDaemon(true);
                return thread;
            });
            pollExecutor.scheduleWithFixedDelay(NowPlaying::poll, 0L, 200L, TimeUnit.MILLISECONDS);
        }
    }

    private static void poll() {
        if (System.currentTimeMillis() - lastSelectedMillis <= 5000L) {
            try {
                Track nowPlaying = null;

                try {
                    WindowsMedia.Line line = null;
                    Track nowPlaying3 = null;

                    for (WindowsMedia.Line session : WindowsMedia.sessions()) {
                        String owner = session.owner();
                        String message = session.title().trim();
                        String artist = session.artist().trim();
                        boolean playing = session.playing();
                        String text6 = artist.toLowerCase(Locale.ROOT);
                        boolean flag = artist.isEmpty()
                            || text6.contains("youtube")
                            || text6.contains("soundcloud")
                            || text6.contains("spotify")
                            || text6.contains("chrome")
                            || text6.contains("edge")
                            || text6.contains("firefox");
                        if (flag && (message.contains(" - ") || message.contains(" – ") || message.contains(" — "))) {
                            String text7 = message.contains(" - ") ? " - " : (message.contains(" – ") ? " – " : " — ");
                            int i = message.indexOf(text7);
                            artist = message.substring(0, i).trim();
                            message = message.substring(i + text7.length()).trim();
                        }

                        message = cleanTitle(message);
                        Track nowPlaying4 = new Track(artist, message, playing, owner);
                        if (playing) {
                            line = session;
                            nowPlaying3 = nowPlaying4;
                            break;
                        }

                        if (nowPlaying3 == null) {
                            line = session;
                            nowPlaying3 = nowPlaying4;
                        }
                    }

                    if (line != null) {
                        sessionOwner = line.owner();
                        nowPlaying = nowPlaying3;
                        long positionSeconds = line.positionSeconds();
                        long durationSeconds = line.durationSeconds();
                        positionSample = positionSeconds >= 0L ? samplePosition(nowPlaying3, positionSeconds, nowMillis(), positionSample) : null;
                        if (durationSeconds > 5L && durationSeconds <= 2147483647L) {
                            String text8 = (nowPlaying3.artist() + ":::" + nowPlaying3.message()).toLowerCase(Locale.ROOT);
                            KNOWN_DURATIONS.put(text8, (int)durationSeconds);
                        }
                    } else {
                        sessionOwner = null;
                        positionSample = null;
                    }
                } catch (Throwable throwable) {
                    positionSample = null;
                    System.out.println("[NowPlayingDebug] MediaPlayerInfo failed: " + throwable);
                }

                if (nowPlaying != null) {
                    currentTitle = nowPlaying.message();
                    currentArtist = nowPlaying.artist();
                    track = nowPlaying;
                    return;
                }

                Track nowPlaying5 = find(source);
                if (nowPlaying5 != null && nowPlaying5.present()) {
                    currentTitle = nowPlaying5.message();
                    currentArtist = nowPlaying5.artist();
                    track = nowPlaying5;
                } else {
                    currentTitle = "";
                    currentArtist = "";
                    track = Track.NONE;
                }

                pollFailures = 0;
            } catch (Throwable throwable2) {
                pollFailures++;
                if (pollFailures == 1 || pollFailures % 150 == 0) {
                    Minee.LOGGER.warn("[zelesta] now playing poll failed (attempt {}): {}", pollFailures, throwable2.toString());
                }
            }
        }
    }

    private static Track find(Source source) {
        Track[] nowPlayings = new Track[]{Track.NONE};
        char[] cs = new char[256];
        User32.INSTANCE.EnumWindows((hwnd, pointer) -> {
            if (!User32.INSTANCE.IsWindowVisible(hwnd)) {
                return true;
            } else {
                int i = User32.INSTANCE.GetWindowTextLength(hwnd);
                if (i > 0 && i <= 512) {
                    char[] cs2 = new char[i + 1];
                    User32.INSTANCE.GetWindowText(hwnd, cs2, cs2.length);
                    String message2 = new String(cs2).replace(String.valueOf('\u0000'), "").trim();
                    if (message2.isEmpty()) {
                        return true;
                    }

                    User32.INSTANCE.GetClassName(hwnd, cs, cs.length);
                    String text7 = new String(cs).replace(String.valueOf('\u0000'), "").trim();
                    if ("Chrome_WidgetWin_0".equalsIgnoreCase(text7) || "Chrome_WidgetWin_1".equalsIgnoreCase(text7)) {
                        String text8 = processName(hwnd);
                        if (text8.equalsIgnoreCase("spotify.exe")) {
                            if (message2.equalsIgnoreCase("Spotify") || message2.startsWith("Spotify Free") || message2.startsWith("Spotify Premium")) {
                                nowPlayings[0] = Track.NONE;
                                return false;
                            }

                            if (message2.contains(" - ")) {
                                int i2 = message2.indexOf(" - ");
                                String artist = message2.substring(0, i2).trim();
                                String message = message2.substring(i2 + 3).trim();
                                nowPlayings[0] = new Track(artist, message, true, "Spotify");
                                return false;
                            }
                        }
                    }

                    String text9 = processName(hwnd);
                    Track nowPlaying = parse(text9, message2, source);
                    if (nowPlaying != null) {
                        nowPlayings[0] = nowPlaying;
                        return !nowPlaying.isPlaying();
                    }
                }

                return true;
            }
        }, null);
        return nowPlayings[0];
    }

    private static String processName(HWND hwnd) {
        IntByReference intByReference = new IntByReference();
        User32.INSTANCE.GetWindowThreadProcessId(hwnd, intByReference);
        Optional<String> optional = ProcessHandle.of(intByReference.getValue()).flatMap(processHandle -> processHandle.info().command());
        if (optional.isEmpty()) {
            return "";
        } else {
            String text6 = optional.get();
            int i = Math.max(text6.lastIndexOf(92), text6.lastIndexOf(47));
            return text6.substring(i + 1).toLowerCase(Locale.ROOT);
        }
    }

    static Track parse(String text6, String message, Source source) {
        boolean flag = text6.equals("spotify.exe");
        if (flag && source != Source.YOUTUBE) {
            String text7 = message.toLowerCase(Locale.ROOT);
            if (text7.startsWith("spotify")) {
                return new Track("", "Spotify", false, "Spotify");
            } else {
                int i = message.indexOf(" - ");
                return i > 0
                    ? new Track(message.substring(0, i).trim(), message.substring(i + 3).trim(), true, "Spotify")
                    : new Track("", message, true, "Spotify");
            }
        } else {
            Predicate<String> predicate = text8 -> text8.equals("chrome.exe")
                || text8.equals("msedge.exe")
                || text8.equals("firefox.exe")
                || text8.equals("opera.exe")
                || text8.equals("browser.exe")
                || text8.equals("yandex.exe")
                || text8.equals("brave.exe")
                || text8.equals("vivaldi.exe")
                || text8.equals("arc.exe")
                || text8.equals("zen.exe");
            if (predicate.test(text6) && source != Source.SPOTIFY) {
                String text9 = message.replaceAll(
                    " [—-] (Google Chrome|Microsoft Edge|Mozilla Firefox|Opera|Яндекс Браузер|Brave|Vivaldi|Arc|Zen Browser|Zen)$", ""
                );
                text9 = text9.replaceFirst("^\\(\\d+\\)\\s*", "").trim();
                if (text9.endsWith(" - YouTube Music")) {
                    String text10 = text9.substring(0, text9.length() - " - YouTube Music".length()).trim();
                    int i2 = text10.lastIndexOf(" • ");
                    return i2 > 0
                        ? new Track(
                            text10.substring(i2 + 3).trim(), cleanTitle(text10.substring(0, i2).trim()), true, "YouTube Music"
                        )
                        : new Track("", cleanTitle(text10), true, "YouTube Music");
                }

                if (text9.endsWith(" - YouTube") || text9.endsWith(" | YouTube") || text9.endsWith(" • YouTube")) {
                    String text11 = text9.replaceAll(" [—-|•] YouTube$", "").trim();
                    String text12 = text11.contains(" - ") ? " - " : (text11.contains(" – ") ? " – " : (text11.contains(" — ") ? " — " : null));
                    if (text12 != null) {
                        int i3 = text11.indexOf(text12);
                        String artist = text11.substring(0, i3).trim();
                        String title = cleanTitle(text11.substring(i3 + text12.length()).trim());
                        return new Track(artist, title, true, "YouTube");
                    }

                    return new Track("", cleanTitle(text11), true, "YouTube");
                }

                if (text9.endsWith("SoundCloud")) {
                    String text13 = SOUNDCLOUD_SUFFIX_PATTERN.matcher(text9).replaceFirst("");
                    text13 = STREAM_PREFIX_PATTERN.matcher(text13).replaceFirst("").trim();
                    if (text13.isEmpty()) {
                        return null;
                    }

                    Matcher matcher = TITLE_BY_ARTIST_PATTERN.matcher(text13);
                    String artist2 = matcher.matches() ? matcher.group(2).trim() : "";
                    String text14 = matcher.matches() ? matcher.group(1).trim() : text13;
                    int i4 = text14.indexOf(" - ");
                    if (i4 > 0) {
                        return new Track(
                            text14.substring(0, i4).trim(), cleanTitle(text14.substring(i4 + 3).trim()), true, "SoundCloud"
                        );
                    }

                    return new Track(artist2, cleanTitle(text14), true, "SoundCloud");
                }

                if (text9.endsWith(" - Spotify")
                    || text9.contains("Spotify – Web Player")
                    || text9.contains("Spotify - Web Player")
                    || text9.startsWith("Spotify - ")) {
                    String text15 = text9.replaceAll(" [—-] Spotify.*$", "").trim();
                    int i5 = text15.indexOf(" • ");
                    if (i5 > 0) {
                        return new Track(
                            text15.substring(i5 + 3).trim(), cleanTitle(text15.substring(0, i5).trim()), true, "Spotify"
                        );
                    }

                    int i6 = text15.indexOf(" - ");
                    if (i6 > 0) {
                        return new Track(
                            text15.substring(0, i6).trim(), cleanTitle(text15.substring(i6 + 3).trim()), true, "Spotify"
                        );
                    }

                    if (!text15.isEmpty() && !text15.equalsIgnoreCase("Spotify") && !text15.contains("Web Player")) {
                        return new Track("", cleanTitle(text15), true, "Spotify");
                    }
                }
            }

            return null;
        }
    }

    private static void control(int i, int i2) {
        String sessionOwner2 = sessionOwner;
        ScheduledExecutorService scheduledExecutorService = pollExecutor;
        if (sessionOwner2 != null && scheduledExecutorService != null) {
            scheduledExecutorService.execute(() -> {
                try {
                    if (!WindowsMedia.command(sessionOwner2, i)) {
                        pressMediaKey(i2);
                    }
                } catch (Throwable throwable) {
                    pressMediaKey(i2);
                }
            });
        } else {
            pressMediaKey(i2);
        }
    }

    public static void playPause() {
        control(track.isPlaying() ? 11 : 10, VK_MEDIA_PLAY_PAUSE);
        if (track.present()) {
            track = new Track(track.artist(), track.message(), !track.isPlaying(), track.app());
        }

        if (pollExecutor != null) {
            pollExecutor.schedule(NowPlaying::poll, 100L, TimeUnit.MILLISECONDS);
        }
    }

    public static void next() {
        control(16, VK_MEDIA_NEXT_TRACK);
        if (pollExecutor != null) {
            pollExecutor.schedule(NowPlaying::poll, 150L, TimeUnit.MILLISECONDS);
        }
    }

    public static void getPrevious() {
        control(17, VK_MEDIA_PREV_TRACK);
        if (pollExecutor != null) {
            pollExecutor.schedule(NowPlaying::poll, 150L, TimeUnit.MILLISECONDS);
        }
    }

    public static String cleanTitle(String text6) {
        return text6 == null
            ? ""
            : text6.replaceAll(
                    "(?i)\\s*[\\[\\(](speed\\s*up|sped\\s*up|slowed|reverb|nightcore|remix|official\\s*(music\\s*)?(video|audio)?|lyric\\s*video|lyrics|teledysk|klip|audio|visualizer|video|hd|4k|hq|clip\\s*officiel|feat\\.?\\s*[^)\\]]+|ft\\.?\\s*[^)\\]]+|prod\\.?\\s*(by\\s*)?[^)\\]]+)[\\]\\)]",
                    ""
                )
                .replaceAll("(?i)\\s*-\\s*(speed\\s*up|sped\\s*up|slowed|nightcore|topic|official\\s*video|teledysk)", "")
                .replaceAll("^\\(\\d+\\)\\s*", "")
                .replaceAll("^[\"']|[\"']$", "")
                .trim();
    }

    private static NativeImage generateCoverArt(String text6, String text7) {
        int width = 128;
        NativeImage nativeImage = new NativeImage(Format.RGBA, width, width, false);
        float f = width / 2.0F;
        float f2 = width / 2.0F;
        int i = Math.abs((text6 + "::" + text7).hashCode());
        int i2 = 120 + i % 110;
        int i3 = 80 + (i >> 8) % 110;
        int i4 = 180 + (i >> 16) % 75;

        for (int j = 0; j < width; j++) {
            for (int k = 0; k < width; k++) {
                float f3 = k - f;
                float f4 = j - f2;
                float f5 = (float)Math.sqrt(f3 * f3 + f4 * f4);
                int color;
                if (f5 > f) {
                    color = 0;
                } else if (f5 > f - 2.0F) {
                    float f6 = Math.clamp((f - f5) / 2.0F, 0.0F, 1.0F);
                    color = (int)(f6 * 255.0F) << 24 | 1118486;
                } else if (f5 > 28.0F) {
                    float f7 = (float)Math.sin(f5 * 1.8F);
                    int i5 = 22 + (int)(f7 * 10.0F);
                    float f8 = (float)Math.atan2(f4, f3);
                    float f9 = (float)Math.pow(Math.abs(Math.cos(f8 * 2.0F + 0.5F)), 8.0) * 35.0F;
                    i5 = Math.clamp((long)(i5 + (int)f9), 12, 85);
                    color = 0xFF000000 | i5 << 16 | i5 << 8 | i5 + 4;
                } else if (f5 > 9.0F) {
                    float f10 = (f5 - 9.0F) / 19.0F;
                    int i6 = Math.clamp((long)((int)(i2 * (1.0F - f10 * 0.4F))), 0, 255);
                    int i7 = Math.clamp((long)((int)(i3 * (1.0F - f10 * 0.4F))), 0, 255);
                    int i8 = Math.clamp((long)((int)(i4 * (1.0F - f10 * 0.4F))), 0, 255);
                    color = 0xFF000000 | i6 << 16 | i7 << 8 | i8;
                } else {
                    color = -16250870;
                }

                nativeImage.setColorArgb(k, j, color);
            }
        }

        return nativeImage;
    }

    private static void registerTexture(String text6, NativeImage image) {
        MinecraftClient client = MinecraftClient.getInstance();
        client.execute(() -> {
            try {
                NativeImageBackedTexture texture = new NativeImageBackedTexture(() -> "album_art", image);
                texture.upload();
                Identifier id = Identifier.of("zelesta", "album_" + Math.abs(text6.hashCode()));
                client.getTextureManager().registerTexture(id, texture);
                COVER_CACHE.put(text6, id);
                latestCover = id;
            } catch (Throwable ignored) {
            }
        });
    }

    public static Identifier albumCover(Track nowPlaying) {
        if (nowPlaying != null && nowPlaying.present()) {
            String artworkRequestKey2 = (nowPlaying.artist() + ":::" + nowPlaying.message()).toLowerCase(Locale.ROOT);
            if (COVER_CACHE.containsKey(artworkRequestKey2)) {
                return COVER_CACHE.get(artworkRequestKey2);
            }

            if (!artworkRequestKey2.equals(artworkRequestKey)) {
                artworkRequestKey = artworkRequestKey2;
                CompletableFuture.runAsync(
                    () -> {
                        try {
                            byte[] artwork = null;
                            String sessionOwner2 = sessionOwner;
                            if (sessionOwner2 != null) {
                                try {
                                    artwork = WindowsMedia.artwork(sessionOwner2);
                                } catch (Throwable ignored) {
                                }
                            }

                            if (artwork != null && artwork.length > 0 && artwork.length <= 5242880) {
                                try {
                                    try (ByteArrayInputStream stream = new ByteArrayInputStream(artwork)) {
                                    NativeImage nativeImage = NativeImage.read(stream);
                                    if (nativeImage != null
                                        && nativeImage.getWidth() > 0
                                        && nativeImage.getHeight() > 0
                                        && nativeImage.getWidth() <= 2048
                                        && nativeImage.getHeight() <= 2048) {
                                        registerTexture(artworkRequestKey2, nativeImage);
                                        return;
                                    }

                                    if (nativeImage != null) {
                                        nativeImage.close();
                                    }
                                }
                            } catch (Throwable ignored2) {
                                }
                            }

                            String title = cleanTitle(nowPlaying.message());
                            String artist = nowPlaying.artist();
                            String text9 = (artist != null && !artist.isEmpty() ? artist + " " : "") + title;
                            if (title.contains(" - ")) {
                                text9 = title.replace(" - ", " ");
                            }

                            String text10 = "https://itunes.apple.com/search?term="
                                + URLEncoder.encode(text9, StandardCharsets.UTF_8)
                                + "&entity=song&limit=1";
                            HttpClient httpClient = HttpClient.newBuilder()
                                .followRedirects(Redirect.ALWAYS)
                                .connectTimeout(Duration.ofSeconds(3L))
                                .build();
                            HttpRequest httpRequest = HttpRequest.newBuilder(URI.create(text10))
                                .timeout(Duration.ofSeconds(3L))
                                .header(
                                    "User-Agent",
                                    BROWSER_USER_AGENT
                                )
                                .GET()
                                .build();
                            HttpResponse<String> httpResponse = httpClient.send(httpRequest, BodyHandlers.ofString());
                            String text11 = null;
                            if (httpResponse.statusCode() == 200) {
                                String body = httpResponse.body();
                                boolean flag = true;
                                if (artist != null && !artist.isEmpty()) {
                                    String text12 = body.toLowerCase(Locale.ROOT);
                                    String text13 = artist.toLowerCase(Locale.ROOT);
                                    flag = text12.contains("\"artistname\":\"" + text13) || text12.contains(text13);
                                }

                                if (flag) {
                                    int i = body.indexOf("\"artworkUrl100\":\"");
                                    if (i > 0) {
                                        int i2 = i + 17;
                                        int i3 = body.indexOf("\"", i2);
                                        if (i3 > i2) {
                                            text11 = body.substring(i2, i3).replace("100x100bb.jpg", "300x300bb.jpg");
                                        }
                                    }
                                }
                            }

                            boolean flag2 = false;
                            if (text11 != null) {
                                try {
                                    HttpRequest httpRequest2 = HttpRequest.newBuilder(URI.create(text11))
                                        .timeout(Duration.ofSeconds(3L))
                                        .header(
                                            "User-Agent",
                                            BROWSER_USER_AGENT
                                        )
                                        .GET()
                                        .build();
                                    HttpResponse<byte[]> httpResponse2 = httpClient.send(httpRequest2, BodyHandlers.ofByteArray());
                                    if (httpResponse2.statusCode() == 200
                                        && httpResponse2.body() != null
                                        && httpResponse2.body().length > 0
                                        && httpResponse2.body().length <= 5242880) {
                                        try (ByteArrayInputStream stream2 = new ByteArrayInputStream(httpResponse2.body())) {
                                            NativeImage image = NativeImage.read(stream2);
                                            if (image != null
                                                && image.getWidth() > 0
                                                && image.getHeight() > 0
                                                && image.getWidth() <= 2048
                                                && image.getHeight() <= 2048) {
                                                registerTexture(artworkRequestKey2, image);
                                                flag2 = true;
                                            } else if (image != null) {
                                                image.close();
                                            }
                                        }
                                    }
                                } catch (Throwable ignored3) {
                                }
                            }

                            if (!flag2) {
                                NativeImage coverArt = generateCoverArt(title, artist);
                                registerTexture(artworkRequestKey2, coverArt);
                            }
                        } catch (Throwable ignored4) {
                        }
                    }
                );
            }

            return latestCover != null ? latestCover : COVER_CACHE.get(artworkRequestKey2);
        } else {
            return null;
        }
    }

    public static boolean isInstrumentalText(String text6) {
        if (text6 == null) {
            return true;
        } else {
            String text7 = text6.trim();
            if (text7.isEmpty()) {
                return true;
            } else {
                String text8 = text7.replaceAll("^[\\(\\[\\{\\s]+|[\\)\\]\\}\\s]+$", "").trim().toLowerCase(Locale.ROOT);
                if (text8.isEmpty()) {
                    return true;
                } else if (text8.matches(
                    "^(sounds?|music|instrumental(\\s*break)?|guitar(\\s*solo)?|drum(\\s*solo)?|piano(\\s*solo)?|sax(ophone)?(\\s*solo)?|solo|intro(duction)?|outro|applause|cheering|cheers|laughter|laughing|whistling|beatboxing?|interlude|bridge|silence|pause|drop|break|vocalizing|ambient(\\s*sounds?)?|crowd|horns?)$"
                )) {
                    return true;
                } else {
                    boolean flag = true;

                    for (int i = 0; i < text8.length(); i++) {
                        char c = text8.charAt(i);
                        if (Character.isLetterOrDigit(c)) {
                            flag = false;
                            break;
                        }
                    }

                    return flag;
                }
            }
        }
    }

    public static String sanitizeLyricText(String text6) {
        if (text6 == null) {
            return "";
        } else {
            String text7 = text6.trim();
            if (isInstrumentalText(text7)) {
                return "";
            } else {
                text7 = text7.replaceAll(
                    "(?i)[\\[\\(](sounds?|music|instrumental(\\s*break)?|guitar(\\s*solo)?|drum(\\s*solo)?|piano(\\s*solo)?|intro|outro|applause|cheering|laughter|whistling|solo|interlude)[\\]\\)]",
                    ""
                );
                return text7.replaceAll("\\s+", " ").trim();
            }
        }
    }

    public static String cueLabel(String text6) {
        if (text6 == null) {
            return "";
        } else {
            String text7 = text6.replaceAll("[\\(\\)\\[\\]\\{\\}]", " ").replaceAll("\\s+", " ").trim().toLowerCase(Locale.ROOT);

            for (int i = 0; i < text7.length(); i++) {
                if (Character.isLetterOrDigit(text7.charAt(i))) {
                    return text7;
                }
            }

            return "";
        }
    }

    public static int syllables(String text6) {
        if (text6 != null && !text6.isEmpty()) {
            int i = 0;
            boolean flag = false;
            boolean flag2 = false;
            String text7 = text6.toLowerCase(Locale.ROOT);

            for (int j = 0; j < text7.length(); j++) {
                char c = text7.charAt(j);
                if (!Character.isIdeographic(c) && (c < 12352 || c > 12543) && (c < '가' || c > '\ud7af')) {
                    if (!Character.isLetterOrDigit(c)) {
                        flag = false;
                    } else {
                        flag2 = true;
                        boolean flag3 = VOWELS.indexOf(c) >= 0;
                        if (flag3 && !flag) {
                            i++;
                        }

                        flag = flag3;
                    }
                } else {
                    i++;
                    flag = false;
                }
            }

            return i == 0 && flag2 ? 1 : i;
        } else {
            return 0;
        }
    }

    public static long vocalEndMs(LyricLine line) {
        if (line.hasWordTimings() && line.wordEndMs().length > 0) {
            return Math.max(line.startMs() + 1L, line.wordEndMs()[line.wordEndMs().length - 1]);
        } else {
            long l = Math.max(1L, line.endMs() - line.startMs());
            int i = 0;
            if (line.words() != null) {
                for (String word : line.words()) {
                    i += syllables(word);
                }
            }

            long l2 = (long)((BASE_LINE_MILLIS + Math.max(1, i) * MILLIS_PER_SYLLABLE) * LINE_DURATION_FACTOR);
            long l3 = l - Math.min(300L, l / 12L);
            return line.startMs() + Math.max(Math.min(l, 400L), Math.min(l3, l2));
        }
    }

    public static long displayEndMs(LyricLine line) {
        long l = vocalEndMs(line) + LINE_LINGER_MILLIS;
        return line.endMs() - l >= MIN_BREAK_MILLIS ? l : line.endMs();
    }

    public static int lineIndexAt(List<LyricLine> line2s, long l) {
        int i = -1;
        int i2 = 0;

        while (i2 < line2s.size() && line2s.get(i2).startMs() <= l) {
            i = i2++;
        }

        return i;
    }

    public static LyricLine activeLine(List<LyricLine> line2s, long l) {
        if (line2s != null && !line2s.isEmpty()) {
            int i = lineIndexAt(line2s, l);
            if (i < 0) {
                return null;
            } else {
                LyricLine line = line2s.get(i);
                if (!line.isInstrumental() && line.text() != null && !line.text().isBlank()) {
                    return l < displayEndMs(line) ? line : null;
                } else {
                    return null;
                }
            }
        } else {
            return null;
        }
    }

    public static List<LyricLine> parseRawLrcString(String unescapeUnicode2) {
        if (unescapeUnicode2 != null && !unescapeUnicode2.trim().isEmpty()) {
            unescapeUnicode2 = unescapeUnicode(unescapeUnicode2);
            List<LyricLine> line2s = new ArrayList<>();

            @Environment(EnvType.CLIENT)
            record Line(long timeMs, String text) {
            }

            List<Line> value2 = new ArrayList<>();

            for (String text7 : unescapeUnicode2.split("\n")) {
                Matcher matcher = LRC_TIMESTAMP_PATTERN.matcher(text7);
                List<Long> list2 = new ArrayList<>();

                int i;
                for (i = 0; matcher.region(i, text7.length()).lookingAt(); i = matcher.end()) {
                    long longValue = Long.parseLong(matcher.group(1));
                    long longValue2 = Long.parseLong(matcher.group(2));
                    String text8 = matcher.group(3);
                    long l = text8 == null ? 0L : Long.parseLong((text8 + "00").substring(0, 3));
                    list2.add(longValue * 60000L + longValue2 * 1000L + l);
                }

                String text9 = text7.substring(i).trim();

                for (long timeMs2 : list2) {
                    value2.add(new Line(timeMs2, text9));
                }
            }

            value2.sort(Comparator.comparingLong(Line::timeMs));
            int i2 = 0;

            while (i2 < value2.size()) {
                long startMs = value2.get(i2).timeMs();
                List<CharSequence> charSequences = new ArrayList<>();
                String cueLabel2 = "";

                do {
                    String text11 = value2.get(i2++).text();
                    String sanitizeLyricText2 = sanitizeLyricText(text11);
                    if (!sanitizeLyricText2.isEmpty()) {
                        if (!charSequences.contains(sanitizeLyricText2)) {
                            charSequences.add(sanitizeLyricText2);
                        }
                    } else if (cueLabel2.isEmpty()) {
                        cueLabel2 = cueLabel(text11);
                    }
                } while (i2 < value2.size() && value2.get(i2).timeMs() == startMs);

                long endMs = i2 < value2.size() ? value2.get(i2).timeMs() : startMs + 4500L;
                if (!charSequences.isEmpty()) {
                    String text13 = String.join(" ", charSequences);
                    line2s.add(new LyricLine(startMs, endMs, text13, text13.split("\\s+"), false));
                } else if (!cueLabel2.isEmpty()) {
                    line2s.add(new LyricLine(startMs, endMs, cueLabel2, new String[0], true));
                }
            }

            return line2s;
        } else {
            return List.of();
        }
    }

    private static boolean containsCyrillic(String text6) {
        if (text6 == null) {
            return false;
        } else {
            for (int i = 0; i < text6.length(); i++) {
                char c = text6.charAt(i);
                if (c >= 1024 && c <= 1279 || c >= 1280 && c <= 1327) {
                    return true;
                }
            }

            return false;
        }
    }

    private static boolean isUnwantedCyrillic(String text6, String text7, String text8) {
        if (text8 != null && !text8.isEmpty()) {
            boolean flag = containsCyrillic(text6) || containsCyrillic(text7);
            if (!flag) {
                int i = 0;
                int i2 = 0;

                for (int j = 0; j < text8.length(); j++) {
                    char c = text8.charAt(j);
                    if ((c < 1024 || c > 1279) && (c < 1280 || c > 1327)) {
                        if (c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= 192 && c <= 591) {
                            i2++;
                        }
                    } else {
                        i++;
                    }
                }

                if (i > 10 && i > i2 * 0.3) {
                    return true;
                }
            }

            return false;
        } else {
            return false;
        }
    }

    private static List<LyricLine> parseLrcPlain(String text6, String text7, String text8, int i, boolean flag) {
        return parseLrc(text6, text7, text8, i, flag, false);
    }

    static List<LyricLine> parseLrc(String text6, String text7, String text8, int i, boolean flag, boolean flag2) {
        JsonElement jsonElement;
        try {
            jsonElement = JsonParser.parseString(text6);
        } catch (JsonParseException exception) {
            Minee.LOGGER.warn("[zelesta] lyrics response is not valid JSON: {}", exception.toString());
            return null;
        }

        JsonArray jsonArray = new JsonArray();
        if (jsonElement.isJsonObject()) {
            jsonArray.add(jsonElement);
        } else if (jsonElement.isJsonArray()) {
            jsonArray = jsonElement.getAsJsonArray();
        }

        JsonObject jsonObject = bestLrclibMatch(jsonArray, text7, text8, i, flag, flag2);
        if (jsonObject == null) {
            return null;
        } else {
            String text9 = optString(jsonObject, "syncedLyrics");
            List<LyricLine> rawLrcString = parseRawLrcString(text9);
            if (!rawLrcString.isEmpty() && jsonObject.has("hasWordSync") && jsonObject.get("hasWordSync").getAsBoolean()) {
                rawLrcString = mergeWordTimings(rawLrcString, LyricsParser.parse(optString(jsonObject, "lyricsfile")));
            }

            return rawLrcString.isEmpty() ? null : rawLrcString;
        }
    }

    private static List<LyricLine> mergeWordTimings(List<LyricLine> line2s, List<LyricLine> line2s2) {
        Map<Long, LyricLine> map = new HashMap<>();

        for (LyricLine line : line2s2) {
            if (line.hasWordTimings()) {
                map.put(line.startMs(), line);
            }
        }

        List<LyricLine> line2s3 = new ArrayList<>(line2s.size());

        for (LyricLine line22 : line2s) {
            LyricLine line23 = map.get(line22.startMs());
            if (line23 != null && !line22.isInstrumental() && Arrays.equals((Object[])line22.words(), (Object[])line23.words())) {
                line2s3.add(
                    new LyricLine(
                        line22.startMs(), line22.endMs(), line22.text(), line22.words(), false, line23.wordStartMs(), line23.wordEndMs()
                    )
                );
            } else {
                line2s3.add(line22);
            }
        }

        return line2s3;
    }

    private static JsonObject bestLrclibMatch(JsonArray jsonArray, String text6, String text7, int i, boolean flag, boolean flag2) {
        String title = cleanTitle(text6).toLowerCase(Locale.ROOT);
        String text9 = text7 != null ? text7.toLowerCase(Locale.ROOT) : "";
        JsonObject json = null;
        double d = -1.0;
        boolean flag3 = false;
        List<JsonObject> jsons = new ArrayList<>();
        List<Set<String>> sets = new ArrayList<>();
        int i2 = 0;

        for (JsonElement jsonElement : jsonArray) {
            if (jsonElement.isJsonObject()) {
                JsonObject json2 = jsonElement.getAsJsonObject();
                String text10 = optString(json2, "syncedLyrics");
                if (text10 != null) {
                    String text11 = Optional.ofNullable(optString(json2, "trackName")).orElse("").toLowerCase(Locale.ROOT);
                    String text12 = Optional.ofNullable(optString(json2, "artistName")).orElse("").toLowerCase(Locale.ROOT);
                    boolean flag4 = !text11.isEmpty() && (text11.contains(title) || title.contains(text11));
                    boolean flag5 = !text9.isEmpty() && !text12.isEmpty() && (text12.contains(text9) || text9.contains(text12));
                    double d2 = i > 0 && json2.has("duration") && !json2.get("duration").isJsonNull()
                        ? Math.abs(json2.get("duration").getAsDouble() - i)
                        : Double.MAX_VALUE;
                    boolean flag6 = d2 <= 2.0;
                    if (json2.has("hasWordSync") && json2.get("hasWordSync").getAsBoolean()) {
                        boolean flag7 = true;
                    } else {
                        boolean flag8 = false;
                    }

                    if (flag4 && (flag5 || flag6)) {
                        jsons.add(json2);
                        sets.add(wordSet(text10));
                        if (isUnwantedCyrillic(text6, text7, text10)) {
                            i2++;
                        }
                    }
                }
            }
        }

        boolean flag9 = jsons.size() >= 3 && i2 * 2 > jsons.size();

        for (int j = 0; j < jsons.size(); j++) {
            JsonObject json3 = jsons.get(j);
            boolean isUnwantedCyrillic2 = isUnwantedCyrillic(text6, text7, optString(json3, "syncedLyrics"));
            if (flag2 || isUnwantedCyrillic2 == flag9) {
                String text13 = Optional.ofNullable(optString(json3, "artistName")).orElse("").toLowerCase(Locale.ROOT);
                boolean flag11 = !text9.isEmpty() && !text13.isEmpty() && (text13.contains(text9) || text9.contains(text13));
                double d3 = i > 0 && json3.has("duration") && !json3.get("duration").isJsonNull()
                    ? Math.abs(json3.get("duration").getAsDouble() - i)
                    : Double.MAX_VALUE;
                boolean flag12 = d3 <= 2.0;
                boolean flag13 = json3.has("hasWordSync") && json3.get("hasWordSync").getAsBoolean();
                if (!flag || flag13 && flag12) {
                    int i3 = 0;

                    for (int k = 0; k < jsons.size(); k++) {
                        if (k != j && isSimilar(sets.get(j), sets.get(k))) {
                            i3++;
                        }
                    }

                    double d4 = jsons.size() > 1 ? (double)i3 / (jsons.size() - 1) : 0.0;
                    double d5 = (flag11 ? 2 : 0) + (text13.equals(text9) ? 0.5 : 0.0) + (flag12 ? 4 : 0) + 3.0 * d4 + 1.0 / (1.0 + d3);
                    if (d5 > d || d5 == d && flag13 && !flag3) {
                        d = d5;
                        json = json3;
                        flag3 = flag13;
                    }
                }
            }
        }

        return title.isEmpty() ? null : json;
    }

    private static Set<String> wordSet(String text6) {
        Set<String> set = new HashSet<>();

        for (String text7 : text6.replaceAll("\\[[^\\]]*]", " ").toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+")) {
            if (!text7.isEmpty()) {
                set.add(text7);
            }
        }

        return set;
    }

    private static boolean isSimilar(Set<String> set, Set<String> set2) {
        int i = 0;

        for (String text6 : set) {
            if (set2.contains(text6)) {
                i++;
            }
        }

        return i * 2 > set.size() + set2.size() - i;
    }

    private static String optString(JsonObject json, String text6) {
        return json.has(text6) && !json.get(text6).isJsonNull() ? json.get(text6).getAsString() : null;
    }

    private static String unescapeUnicode(String text6) {
        if (text6 != null && text6.contains("\\u")) {
            Matcher matcher = Pattern.compile("\\\\u([0-9a-fA-F]{4})").matcher(text6);
            StringBuilder builder = new StringBuilder();

            while (matcher.find()) {
                int intValue = Integer.parseInt(matcher.group(1), 16);
                matcher.appendReplacement(builder, Matcher.quoteReplacement(String.valueOf((char)intValue)));
            }

            matcher.appendTail(builder);
            return builder.toString();
        } else {
            return text6;
        }
    }

    private static boolean containsChinese(String text6) {
        if (text6 == null) {
            return false;
        } else {
            for (int i = 0; i < text6.length(); i++) {
                char c = text6.charAt(i);
                if (c >= 19968 && c <= '龥') {
                    return true;
                }
            }

            return false;
        }
    }

    private static boolean matchesDuration(JsonObject json, int i) {
        return i > 0
            && json.has("duration")
            && !json.get("duration").isJsonNull()
            && Math.abs(json.get("duration").getAsLong() / 1000.0 - i) <= 2.0;
    }

    private static boolean matchesArtist(JsonObject json, String text6) {
        String text7 = text6 != null ? text6.trim().toLowerCase(Locale.ROOT) : "";
        if (text7.isEmpty()) {
            return false;
        } else if (json.has("artists") && json.get("artists").isJsonArray()) {
            for (JsonElement jsonElement : json.getAsJsonArray("artists")) {
                String text8 = jsonElement.isJsonObject() ? optString(jsonElement.getAsJsonObject(), "name") : null;
                if (text8 != null && !text8.isBlank()) {
                    String text9 = text8.toLowerCase(Locale.ROOT);
                    if (text7.contains(text9) || text9.contains(text7)) {
                        return true;
                    }
                }
            }

            return false;
        } else {
            return false;
        }
    }

    private static List<LyricLine> fetchNeteaseLyrics(HttpClient httpClient, String text6, String text7, String text8, int i) {
        try {
            String text9 = "https://music.163.com/api/search/get/web?csrf_token=&hlpretag=&hlposttag=&s="
                + URLEncoder.encode(text6, StandardCharsets.UTF_8)
                + "&type=1&offset=0&total=true&limit=1";
            HttpRequest httpRequest = HttpRequest.newBuilder(URI.create(text9))
                .timeout(Duration.ofSeconds(3L))
                .header(
                    "User-Agent",
                    BROWSER_USER_AGENT
                )
                .GET()
                .build();
            HttpResponse<String> httpResponse = httpClient.send(httpRequest, BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (httpResponse.statusCode() == 200) {
                JsonElement string = JsonParser.parseString(httpResponse.body());
                if (string.isJsonObject()) {
                    JsonObject json = string.getAsJsonObject().getAsJsonObject("result");
                    if (json != null && json.has("songs")) {
                        JsonArray jsonArray = json.getAsJsonArray("songs");
                        if (jsonArray != null && !jsonArray.isEmpty()) {
                            JsonObject json2 = jsonArray.get(0).getAsJsonObject();
                            String text10 = json2.has("name") && !json2.get("name").isJsonNull() ? json2.get("name").getAsString() : "";
                            String title = cleanTitle(text7).toLowerCase(Locale.ROOT);
                            String text12 = text10.toLowerCase(Locale.ROOT);
                            if (title.isEmpty() || text12.isEmpty() || !title.contains(text12) && !text12.contains(title)) {
                                return null;
                            }

                            if (!matchesArtist(json2, text8) && !matchesDuration(json2, i)) {
                                return null;
                            }

                            String text13 = "https://music.163.com/api/song/lyric?os=pc&id=" + json2.get("id").getAsLong() + "&lv=-1&kv=-1&tv=-1";
                            HttpRequest httpRequest2 = HttpRequest.newBuilder(URI.create(text13))
                                .timeout(Duration.ofSeconds(3L))
                                .header(
                                    "User-Agent",
                                    BROWSER_USER_AGENT
                                )
                                .GET()
                                .build();
                            HttpResponse<String> httpResponse2 = httpClient.send(httpRequest2, BodyHandlers.ofString(StandardCharsets.UTF_8));
                            if (httpResponse2.statusCode() == 200) {
                                JsonObject json3 = JsonParser.parseString(httpResponse2.body()).getAsJsonObject();
                                if (json3.has("lrc")) {
                                    JsonObject lrc = json3.getAsJsonObject("lrc");
                                    if (lrc.has("lyric")) {
                                        String lyric = lrc.get("lyric").getAsString();
                                        if (!containsChinese(text6) && containsChinese(lyric)) {
                                            return null;
                                        }

                                        if (isUnwantedCyrillic(text7, text6, lyric)) {
                                            return null;
                                        }

                                        List<LyricLine> rawLrcString = parseRawLrcString(lyric);
                                        if (rawLrcString != null && !rawLrcString.isEmpty()) {
                                            return rawLrcString;
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        }

        return null;
    }

    public static List<LyricLine> lyrics(Track nowPlaying) {
        if (nowPlaying != null && nowPlaying.present()) {
            String lyricsTrackKey2 = nowPlaying.artist() + ":::" + nowPlaying.message();
            long currentTimeMillis = System.currentTimeMillis();
            if (!lyricsTrackKey2.equals(lyricsTrackKey)) {
                lyricsTrackKey = lyricsTrackKey2;
                currentLyrics = null;
                lyricsRequestedMillis = currentTimeMillis;
                requestLyrics(nowPlaying);
            } else if (currentLyrics == null && currentTimeMillis - lyricsRequestedMillis > 30000L) {
                lyricsRequestedMillis = currentTimeMillis;
                requestLyrics(nowPlaying);
            }

            return currentLyrics;
        } else {
            return null;
        }
    }

    public static boolean hasSyncedLyrics(Track nowPlaying) {
        if (nowPlaying != null && nowPlaying.present()) {
            List<LyricLine> line2s = lyrics(nowPlaying);
            return line2s != null && !line2s.isEmpty();
        } else {
            return false;
        }
    }

    private static void requestLyrics(Track nowPlaying) {
        String text6 = nowPlaying.artist() + ":::" + nowPlaying.message();
        Integer i = KNOWN_DURATIONS.get(text6.toLowerCase(Locale.ROOT));
        int i2 = i != null && i > 5 ? i : 0;
        CompletableFuture.runAsync(() -> {
            try {
                String message = nowPlaying.message();
                String title = cleanTitle(message);
                String text8 = nowPlaying.artist() != null ? nowPlaying.artist().trim() : "";
                HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3L)).build();
                List<LyricLine> line2s = null;
                if (title.contains(" - ") || title.contains(" – ")) {
                    String text9 = title.contains(" - ") ? " - " : " – ";
                    int i3 = title.indexOf(text9);
                    String text10 = title.substring(0, i3).trim();
                    String text11 = title.substring(i3 + text9.length()).trim();
                    line2s = fetchLrclibLyrics(httpClient, lrclibGetUrl(text10, text11, i2), text11, text10, i2, false);
                    if (line2s == null || line2s.isEmpty()) {
                        line2s = fetchLrclibLyrics(httpClient, lrclibSearchUrl(text10 + " " + text11), text11, text10, i2, false);
                    }

                    if (line2s == null || line2s.isEmpty()) {
                        line2s = fetchNeteaseLyrics(httpClient, text10 + " " + text11, text11, text10, i2);
                    }
                }

                if ((line2s == null || line2s.isEmpty()) && !text8.isEmpty()) {
                    line2s = fetchLrclibLyrics(httpClient, lrclibGetUrl(text8, title, i2), title, text8, i2, false);
                }

                if (line2s == null || line2s.isEmpty()) {
                    line2s = fetchLrclibLyrics(httpClient, lrclibSearchUrl((!text8.isEmpty() ? text8 + " " : "") + title), title, text8, i2, false);
                }

                if ((line2s == null || line2s.isEmpty()) && !text8.isEmpty()) {
                    line2s = fetchNeteaseLyrics(httpClient, text8 + " " + title, title, text8, i2);
                }

                if (line2s == null || line2s.isEmpty()) {
                    line2s = fetchLrclibLyrics(httpClient, lrclibSearchUrl(title), title, text8, i2, false);
                }

                if (line2s == null || line2s.isEmpty()) {
                    line2s = fetchNeteaseLyrics(httpClient, title, title, text8, i2);
                }

                if (line2s == null || line2s.isEmpty()) {
                    line2s = fetchLrclibLyrics(httpClient, lrclibSearchUrl(message), message, text8, i2, false);
                }

                if (line2s == null || line2s.isEmpty()) {
                    line2s = fetchNeteaseLyrics(httpClient, message, message, text8, i2);
                }

                if (line2s == null || line2s.isEmpty()) {
                    line2s = requestLrclib(httpClient, lrclibSearchUrl((!text8.isEmpty() ? text8 + " " : "") + title), title, text8, i2, false, true);
                }

                if (line2s != null && !line2s.isEmpty()) {
                    if (text6.equals(lyricsTrackKey)) {
                        currentLyrics = line2s;
                    }

                    if (i2 > 0 && !hasAnyWordTimings(line2s)) {
                        upgradeToWordTimings(httpClient, text6, title, text8, i2, line2s);
                    }
                } else {
                    Minee.LOGGER.info("[zelesta] no lyrics found for \"{}\" by \"{}\"", title, text8);
                }
            } catch (Throwable throwable) {
                Minee.LOGGER.warn("[zelesta] lyrics fetch failed: {}", throwable.toString());
            }
        });
    }

    private static boolean hasAnyWordTimings(List<LyricLine> line2s) {
        return line2s.stream().anyMatch(LyricLine::hasWordTimings);
    }

    private static void upgradeToWordTimings(HttpClient httpClient, String text6, String text7, String text8, int i, List<LyricLine> line2s) {
        String text9 = text7.contains(" - ") ? " - " : " – ";
        int i2 = text7.indexOf(text9);
        String text10 = i2 >= 0 ? text7.substring(0, i2).trim() : text8;
        String text11 = i2 >= 0 ? text7.substring(i2 + text9.length()).trim() : text7;
        String text12 = text10.isEmpty() ? text11 : text10 + " " + text11;
        List<LyricLine> lrclibLyrics = fetchLrclibLyrics(httpClient, lrclibSearchUrl(text12), text11, text10, i, true);
        if (lrclibLyrics != null && hasAnyWordTimings(lrclibLyrics) && text6.equals(lyricsTrackKey) && currentLyrics == line2s) {
            List<LyricLine> line2s2 = mergeWordTimings(line2s, lrclibLyrics);
            if (hasAnyWordTimings(line2s2)) {
                currentLyrics = line2s2;
            }
        }
    }

    private static String lrclibGetUrl(String text6, String text7, int i) {
        String text8 = "https://lrclib.net/api/get?artist_name="
            + URLEncoder.encode(text6, StandardCharsets.UTF_8)
            + "&track_name="
            + URLEncoder.encode(text7, StandardCharsets.UTF_8);
        return i > 0 ? text8 + "&duration=" + i : text8;
    }

    private static String lrclibSearchUrl(String text6) {
        return "https://lrclib.net/api/search?q=" + URLEncoder.encode(text6, StandardCharsets.UTF_8);
    }

    private static List<LyricLine> fetchLrclibLyrics(HttpClient httpClient, String text6, String text7, String text8, int i, boolean flag) {
        return requestLrclib(httpClient, text6, text7, text8, i, flag, false);
    }

    private static List<LyricLine> requestLrclib(
        HttpClient httpClient, String text6, String text7, String text8, int i, boolean flag, boolean flag2
    ) {
        try {
            HttpRequest httpRequest = HttpRequest.newBuilder(URI.create(text6))
                .timeout(Duration.ofSeconds(5L))
                .header("User-Agent", USER_AGENT)
                .GET()
                .build();
            HttpResponse<String> httpResponse = httpClient.send(httpRequest, BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (httpResponse.statusCode() == 429 || httpResponse.statusCode() == 503) {
                long l = httpResponse.headers().firstValueAsLong("Retry-After").orElse(1L);
                Thread.sleep(Math.clamp(l, 1L, 3L) * 1000L);
                httpResponse = httpClient.send(httpRequest, BodyHandlers.ofString(StandardCharsets.UTF_8));
            }

            if (httpResponse.statusCode() == 200) {
                List<LyricLine> lrc = parseLrc(httpResponse.body(), text7, text8, i, flag, flag2);
                if (lrc != null && !lrc.isEmpty()) {
                    return lrc;
                }
            } else if (httpResponse.statusCode() != 404) {
                Minee.LOGGER.info("[zelesta] lyrics request {} returned HTTP {}", text6, httpResponse.statusCode());
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        } catch (Exception exception2) {
            Minee.LOGGER.warn("[zelesta] lyrics request {} failed: {}", text6, exception2.toString());
        }

        return null;
    }

    private static void sendKey(int i, int i2) {
        INPUT input = new INPUT();
        input.type = new DWORD(1L);
        input.input.setType("ki");
        input.input.ki.wVk = new WORD(i);
        input.input.ki.wScan = new WORD(0L);
        input.input.ki.dwFlags = new DWORD(i2);
        input.input.ki.time = new DWORD(0L);
        input.input.ki.dwExtraInfo = new ULONG_PTR(0L);
        User32.INSTANCE.SendInput(new DWORD(1L), (INPUT[])input.toArray(1), input.size());
    }

    private static void pressMediaKey(int i) {
        if (supported()) {
            try {
                sendKey(i, 0);
                sendKey(i, 2);
                lastSelectedMillis = System.currentTimeMillis();
                if (pollExecutor != null) {
                    pollExecutor.schedule(NowPlaying::poll, 350L, TimeUnit.MILLISECONDS);
                }
            } catch (Throwable throwable) {
                Minee.LOGGER.warn("[zelesta] media keys are unavailable: {}", throwable.toString());
            }
        }
    }

    @Environment(EnvType.CLIENT)
    private record PositionSample(Track track, long reportedMs, long positionMs, long sampledAt, boolean playing) {
        long at(long l) {
            return this.playing ? this.positionMs + (l - this.sampledAt) : this.positionMs;
        }

        boolean matches(Track nowPlaying) {
            return this.track.artist().equals(nowPlaying.artist())
                && this.track.message().equals(nowPlaying.message())
                && this.track.app().equals(nowPlaying.app());
        }
    }

    @Environment(EnvType.CLIENT)
    public record LyricLine(long startMs, long endMs, String text, String[] words, boolean isInstrumental, long[] wordStartMs, long[] wordEndMs) {
        public LyricLine(long startMs, long endMs, String text6, String[] words, boolean isInstrumental) {
            this(startMs, endMs, text6, words, isInstrumental, null, null);
        }

        public LyricLine(long startMs, long endMs, String text6, String[] words) {
            this(startMs, endMs, text6, words, NowPlaying.isInstrumentalText(text6));
        }

        public boolean hasWordTimings() {
            return this.wordStartMs != null
                && this.wordEndMs != null
                && this.words != null
                && this.wordStartMs.length == this.words.length
                && this.wordEndMs.length == this.words.length;
        }
    }

    @Environment(EnvType.CLIENT)
    public record Track(String artist, String message, boolean isPlaying, String app) {
        public static final Track NONE = new Track("", "", false, "");

        public boolean present() {
            return !this.message.isEmpty();
        }
    }

    @Environment(EnvType.CLIENT)
    public static enum Source {
        SPOTIFY,
        YOUTUBE,
        ANY;
    }
}
