package tv.dumbtv.home;

import android.content.Context;
import android.graphics.Color;
import android.text.TextUtils;
import android.util.Log;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

/**
 * All settings live in one plain {@code key=value} file in the app's external files dir,
 * so {@code adb pull}/{@code adb push} is the whole export/import story and a hand edit is
 * picked up on the next return to the home screen. Where adb cannot reach that folder
 * (Fire OS 8), the same file can be pushed into the app's media folder instead.
 */
final class Config {
    static final String FILE = "home.conf";
    /** Options › Export settings writes this copy into the media folder, for adb pull. */
    static final String EXPORT = "home-export.conf";
    /**
     * Input to open right after the TV wakes: an input id, or "home" / unset to stay on Home.
     */
    static final String WAKE_INPUT = "wake_input";
    /**
     * How long on home with no key pressed before switching to {@link #WAKE_INPUT}, in minutes,
     * or {@link #IDLE_INSTANT}. "off", unset or 0 disables the idle switch.
     */
    static final String IDLE_INPUT = "idle_input";
    static final String IDLE_INSTANT = "instant";
    /**
     * Stops {@code idle_input}: "off", or until an epoch time in ms. Unset or "0" lets it run.
     */
    static final String IDLE_PAUSE = "idle_pause";

    static final class Choice {
        final String key, title;
        final String[] values, names;
        final String fallback;

        Choice(String key, String title, String fallback, String[] values, String[] names) {
            this.key = key;
            this.title = title;
            this.fallback = fallback;
            this.values = values;
            this.names = names;
        }

        String name(String value) {
            int i = Arrays.asList(values).indexOf(value);
            return i < 0 ? value : names[i];
        }
    }

    static final Choice ACCENT = new Choice("accent", "Accent color", "blue",
            new String[] {"white", "blue", "cyan", "green", "amber", "red", "pink", "violet"},
            new String[] {"White", "Blue", "Cyan", "Green", "Amber", "Red", "Pink", "Violet"});
    static final Choice TILES = new Choice("tiles", "Tile size", "medium",
            new String[] {"small", "medium", "large"},
            new String[] {"Small", "Medium", "Large"});
    static final Choice LAYOUT = new Choice("layout", "Layout", "rows",
            new String[] {"rows", "grid"},
            new String[] {"Rows", "Grid"});
    /**
     * Where the rows sit. Bottom leaves the clock, Options and Settings at the top and moves the
     * rows down to the bottom edge, so the middle of the screen shows the wallpaper.
     */
    static final Choice POSITION = new Choice("position", "Home position", "top",
            new String[] {"top", "bottom"},
            new String[] {"Top", "Bottom"});
    static final Choice ORDER = new Choice("order", "App order", "custom",
            new String[] {"custom", "recent"},
            new String[] {"Your order", "Recently used"});
    static final Choice ALL_APPS = new Choice("all_apps", "All apps section", "off",
            new String[] {"off", "on"},
            new String[] {"Hidden", "Shown"});
    static final Choice LABELS = new Choice("labels", "App names", "focus",
            new String[] {"focus", "always", "never"},
            new String[] {"On focus", "Always", "Never"});
    static final Choice CLOCK = new Choice("clock", "Clock", "auto",
            new String[] {"auto", "24h", "12h"},
            new String[] {"System", "24-hour", "12-hour"});
    /** Free memory under the date, for TVs that are short of it. Shows only; frees nothing. */
    static final Choice MEMORY = new Choice("memory", "Memory meter", "off",
            new String[] {"off", "on"},
            new String[] {"Hidden", "Shown"});
    static final Choice INPUTS = new Choice("inputs", "Inputs row", "on",
            new String[] {"on", "off"},
            new String[] {"Shown", "Hidden"});
    static final Choice SWITCH = new Choice("switch", "Open inputs with", "auto",
            new String[] {"auto", "tv", "home"},
            new String[] {"Automatic", "The TV's app", "dumbtv home"});
    static final Choice BACKGROUND = new Choice("background", "Background", "black",
            new String[] {"black", "graphite", "midnight", "image", "adaptive", "adaptive-tint", "aurora", "video"},
            new String[] {"Black", "Graphite", "Midnight", "Image file", "Adaptive solid", "Adaptive wallpaper tint", "Aurora", "Video file"});
    static final Choice DIM = new Choice("dim", "Image dim", "40",
            new String[] {"0", "20", "40", "60", "80"},
            new String[] {"0%", "20%", "40%", "60%", "80%"});

    static final Choice ROTATE = new Choice("rotate", "Wallpaper rotation", "off",
            new String[] {"off", "visit", "hourly", "daily", "daytime"},
            new String[] {"Off", "Every return home", "Every hour", "Every day", "By time of day"});

    /**
     * For a TV children use: hides Options and Settings and turns off the tile menu, so the home
     * screen only opens apps and inputs. Holding Menu for {@link Home#UNLOCK_MS} opens Options.
     */
    static final Choice LOCK = new Choice("lock", "Child lock", "off",
            new String[] {"off", "on"},
            new String[] {"Off", "On"});

    static final Choice TILE_STYLE = new Choice("tile_style", "App tile style", "original",
            new String[] {"original", "afterglow"}, new String[] {"Original", "Afterglow"});
    /**
     * What app tiles without a banner and input tiles sit on: the opaque dark card, or the corner
     * chips' see-through fill, so the background shows through.
     */
    static final Choice TILE_FILL = new Choice("tile_fill", "Tile fill", "solid",
            new String[] {"clear", "solid"}, new String[] {"See-through", "Solid"});
    /** Options and Settings in the corner: text chips, or icon buttons whose name shows on focus. */
    static final Choice CHIPS = new Choice("chips", "Chip style", "text",
            new String[] {"text", "icons"}, new String[] {"Text", "Icons"});
    /** The banner of hand-picked titles from {@link Library}; hidden anyway while it has none. */
    static final Choice LIBRARY = new Choice("library", "Library banner", "on",
            new String[] {"on", "off"}, new String[] {"Shown", "Hidden"});
    /** The Art button next to Options: paintings from art/ in the media folder, see ArtView. */
    static final Choice ART = new Choice("art", "Art mode", "off",
            new String[] {"off", "on"}, new String[] {"Off", "On"});
    static final Choice ART_CLOCK = new Choice("art_clock", "Art mode clock", "off",
            new String[] {"off", "on", "date"}, new String[] {"Off", "Time", "Time and date"});
    static final Choice ART_EVERY = new Choice("art_every", "Art mode: new picture every", "auto",
            new String[] {"auto", "1", "2", "3", "5", "10", "15", "30"},
            new String[] {"Automatic", "1 min", "2 min", "3 min", "5 min", "10 min", "15 min", "30 min"});
    static final Choice RESTART = new Choice("restart", "Power menu button", "off",
            new String[] {"off", "on"}, new String[] {"Hidden", "Shown"});
    static final Choice KEEP_SCREEN_ON = new Choice("keep_screen_on", "Minimum screen awake time", "default",
            new String[] {"default", "5", "10", "15", "20", "25", "30", "40", "50", "60", "120", "180", "always"},
            new String[] {"System default", "5 min", "10 min", "15 min", "20 min", "25 min", "30 min", "40 min", "50 min", "1 h", "2 h", "3 h", "Always"});
    static final Choice[] CHOICES = {ACCENT, TILES, LAYOUT, POSITION, ORDER, ALL_APPS, LABELS, CLOCK, MEMORY, INPUTS, SWITCH, BACKGROUND, DIM, ROTATE, LOCK, TILE_STYLE, TILE_FILL, CHIPS, LIBRARY, ART, ART_CLOCK, ART_EVERY, RESTART, KEEP_SCREEN_ON};

    static boolean hours24(String clock, boolean system24h) {
        return "24h".equals(clock) || "auto".equals(clock) && system24h;
    }

    static long artEvery(String value, long automaticMs) {
        try {
            int minutes = Integer.parseInt(value);
            return minutes > 0 ? minutes * 60_000L : automaticMs;
        } catch (NumberFormatException e) {
            return automaticMs;
        }
    }

    /** Folder of wallpapers, next to home.conf, that Background › Image file rotates through. */
    static final String WALLPAPERS = "wallpapers";
    /** Folder and list of {@link Library}, next to home.conf like the wallpapers. */
    static final String LIBRARY_DIR = "library", LIBRARY_FILE = "library.conf";
    private static final String OFFSET = "wallpaper.offset";

    private static final int[] ACCENTS = {
        0xFFFFFFFF, 0xFF3D8BFF, 0xFF2BC4E8, 0xFF34C759, 0xFFFFB340, 0xFFFF5147, 0xFFFF5C9D, 0xFFA07CFF,
    };
    private static final int[] BACKGROUNDS = {0xFF000000, 0xFF141518, 0xFF0B1220, 0xFF000000, 0xFF141518, 0xFF141518, 0xFF000000, 0xFF000000};

    private static Config instance;

    final File dir;
    private final File file;
    /** The app's media folder, /sdcard/Android/media/tv.dumbtv.home: adb can write there. */
    private final File shared;
    private final File sharedFile;
    /** What was last applied from the media folder, so the same push is not applied twice. */
    private final File appliedFile;
    private final Map<String, String> values = new LinkedHashMap<>();
    private long signature = Long.MIN_VALUE;
    private int version;
    private long visits;

    static Config get(Context c) {
        if (instance == null) instance = new Config(c.getApplicationContext());
        return instance;
    }

    private Config(Context c) {
        File external = c.getExternalFilesDir(null);
        dir = external != null ? external : c.getFilesDir();
        file = new File(dir, FILE);
        // Fire OS 8 (Android 11) hides /sdcard/Android/data/<pkg> from adb, so nothing can be
        // pushed into the app's own folder. The app's media folder is still writable by adb,
        // so it is used as a second source: wallpapers are read from it, and a settings file
        // pushed there is merged in once.
        File[] media = c.getExternalMediaDirs();
        shared = (media != null && media.length > 0 && media[0] != null) ? media[0] : null;
        sharedFile = shared == null ? null : new File(shared, FILE);
        appliedFile = new File(dir, FILE + ".applied");
        refresh();
    }

    /** Changes every time a setting changes, from the UI or from the file on disk. */
    int version() {
        return version;
    }

    void refresh() {
        long sig = signature();
        if (sig == signature) return;
        signature = sig;
        values.clear();
        if (file.isFile()) read();
        mergeShared();
        version++;
    }

    /** Both files count: a settings file pushed into the media folder has to be noticed too. */
    private long signature() {
        long sig = file.lastModified() * 31 + file.length();
        if (sharedFile != null) sig = sig * 31 + hash(sharedFile);
        return sig;
    }

    /** Content hash, so a push is noticed even when it carries an old timestamp. */
    private static long hash(File f) {
        if (!f.isFile()) return 0;
        try (InputStream in = new FileInputStream(f)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return Arrays.hashCode(out.toByteArray());
        } catch (IOException e) {
            return 0;
        }
    }

    /**
     * Takes the settings from a file pushed into the media folder, the one folder adb can still
     * write on Fire OS 8. The push is applied once: what was applied is remembered, so the same
     * file is not applied again and a later change on the TV is not overwritten by it.
     */
    private void mergeShared() {
        if (sharedFile == null || !sharedFile.isFile()) return;
        Map<String, String> incoming = parse(sharedFile);
        if (incoming.isEmpty()) return;
        if (incoming.equals(parse(appliedFile))) return;
        Map<String, String> merged = new LinkedHashMap<>(values);
        merged.putAll(incoming);
        // The marker goes first and is taken back if the settings cannot be saved, so an import
        // is applied exactly once: a saved import without its marker would be applied again on
        // the next refresh, over whatever was changed in Options since.
        if (!writeSettings(appliedFile, incoming)) {
            signature = Long.MIN_VALUE;
            return;
        }
        if (!writeSettings(file, merged)) {
            if (!appliedFile.delete()) Log.w("dumbtv", "could not withdraw " + appliedFile);
            signature = Long.MIN_VALUE;
            return;
        }
        values.putAll(incoming);
        signature = signature();
    }

    private void read() {
        values.putAll(parse(file));
    }

    private static Map<String, String> parse(File f) {
        Map<String, String> out = new LinkedHashMap<>();
        try (BufferedReader r = new BufferedReader(
                new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8))) {
            for (String line; (line = r.readLine()) != null; ) {
                line = line.trim();
                int eq = line.indexOf('=');
                if (line.startsWith("#") || eq <= 0) continue;
                out.put(line.substring(0, eq).trim(), line.substring(eq + 1).trim());
            }
        } catch (IOException e) {
            Log.w("dumbtv", "could not read " + f, e);
        }
        return out;
    }

    private void save() {
        signature = writeSettings(file, values) ? signature() : Long.MIN_VALUE;
    }

    /**
     * Writes a copy of the settings into the media folder, the one folder adb can read on Fire OS
     * 8. It has its own name so it is never taken for a push: pushing it back as home.conf
     * restores it. Returns the copy, or null when it could not be written.
     */
    File export() {
        if (shared == null || (!shared.isDirectory() && !shared.mkdirs())) return null;
        File copy = new File(shared, EXPORT);
        return writeSettings(copy, values) ? copy : null;
    }

    private static boolean writeSettings(File target, Map<String, String> settings) {
        File tmp = new File(target.getParentFile(), target.getName() + ".tmp");
        try (Writer w = new OutputStreamWriter(new FileOutputStream(tmp), StandardCharsets.UTF_8)) {
            w.write("# dumbtv home. Edit on the TV (Options) or here; unknown keys are kept.\n");
            for (Map.Entry<String, String> e : settings.entrySet()) {
                w.write(e.getKey() + "=" + e.getValue() + "\n");
            }
        } catch (IOException e) {
            Log.w("dumbtv", "could not write " + tmp, e);
            return false;
        }
        if (tmp.renameTo(target)) return true;
        Log.w("dumbtv", "could not replace " + target);
        return false;
    }

    String get(String key, String fallback) {
        String v = values.get(key);
        return v == null || v.isEmpty() ? fallback : v;
    }

    String get(Choice c) {
        String v = values.get(c.key);
        return v != null && Arrays.asList(c.values).contains(v) ? v : c.fallback;
    }

    void set(String key, String value) {
        if (value == null || value.isEmpty()) values.remove(key);
        else values.put(key, value);
        version++;
        save();
    }

    List<String> list(String key) {
        List<String> out = new ArrayList<>();
        for (String s : get(key, "").split(",")) {
            if (!s.trim().isEmpty()) out.add(s.trim());
        }
        return out;
    }

    void setList(String key, List<String> items) {
        // String.join is Android 8+; TextUtils.join keeps Fire OS 6 (Android 7.1) working.
        set(key, TextUtils.join(",", items));
    }

    /** Every key=value with this prefix in one string, to notice when any of them changes. */
    String joined(String prefix) {
        StringBuilder out = new StringBuilder();
        for (Map.Entry<String, String> e : values.entrySet()) {
            if (e.getKey().startsWith(prefix)) out.append(e.getKey()).append('=').append(e.getValue()).append('\n');
        }
        return out.toString();
    }

    void removePrefix(String... prefixes) {
        for (Iterator<String> it = values.keySet().iterator(); it.hasNext(); ) {
            String k = it.next();
            for (String p : prefixes) {
                if (k.startsWith(p)) {
                    it.remove();
                    break;
                }
            }
        }
        version++;
        save();
    }

    int accent() {
        String v = values.get(ACCENT.key);
        if (v != null && v.startsWith("#")) {
            try {
                return Color.parseColor(v) | 0xFF000000;
            } catch (IllegalArgumentException ignored) {
                // falls through to the named palette
            }
        }
        return ACCENTS[Arrays.asList(ACCENT.values).indexOf(get(ACCENT))];
    }

    int background() {
        return BACKGROUNDS[Arrays.asList(BACKGROUND.values).indexOf(get(BACKGROUND))];
    }

    /** Counts returns to the home screen, for the "visit" rotation. */
    void visited() {
        visits++;
    }

    /** Steps the rotation forward by one, so the next wallpaper shows now. */
    void nextWallpaper() {
        set(OFFSET, String.valueOf(offset() + 1));
    }

    private int offset() {
        try {
            return Integer.parseInt(get(OFFSET, "0"));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** 0 morning (6-13 h), 1 afternoon (13-20 h), 2 night. */
    static int period() {
        int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        return h >= 6 && h < 13 ? 0 : h >= 13 && h < 20 ? 1 : 2;
    }

    private static final String[][] PERIOD_WORDS = {
        {"morning", "day"},
        {"afternoon", "evening"},
        {"night", "midnight"},
    };

    /**
     * Files whose name carries a word for {@code period}; empty when others are tagged but not
     * this one, null when no file is tagged at all (then the period just indexes the pool).
     */
    private static List<File> forPeriod(List<File> pool, int period) {
        List<File> fit = new ArrayList<>();
        boolean tagged = false;
        for (File f : pool) {
            // Whole words only, so "sunday.jpg" or "holiday.jpg" is not a morning picture.
            List<String> words = Arrays.asList(f.getName().toLowerCase(Locale.ROOT).split("[^a-z]+"));
            for (int p = 0; p < PERIOD_WORDS.length; p++) {
                for (String w : PERIOD_WORDS[p]) {
                    if (words.contains(w)) {
                        tagged = true;
                        if (p == period && !fit.contains(f)) fit.add(f);
                    }
                }
            }
        }
        return tagged ? fit : null;
    }

    /** Background › Video file: background.mp4 next to home.conf, the app's folder first. */
    static final String VIDEO = "background.mp4";

    File video() {
        File own = new File(dir, VIDEO);
        if (own.isFile()) return own;
        File media = shared == null ? null : new File(shared, VIDEO);
        return media != null && media.isFile() ? media : null;
    }

    List<File> wallpapers() {
        List<File> out = new ArrayList<>();
        addPictures(new File(dir, WALLPAPERS), out);
        if (shared != null) addPictures(new File(shared, WALLPAPERS), out);
        Collections.sort(out, new Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                int byName = a.getName().compareToIgnoreCase(b.getName());
                return byName != 0 ? byName : a.getPath().compareTo(b.getPath());
            }
        });
        return out;
    }

    /** The library folder that holds a library.conf: the app's own first, then the media one. */
    File libraryDir() {
        File own = new File(dir, LIBRARY_DIR);
        if (new File(own, LIBRARY_FILE).isFile()) return own;
        if (shared != null) {
            File media = new File(shared, LIBRARY_DIR);
            if (new File(media, LIBRARY_FILE).isFile()) return media;
        }
        return null;
    }

    private static void addPictures(File folder, List<File> out) {
        File[] files = folder.listFiles();
        if (files == null) return;
        for (File f : files) {
            String n = f.getName().toLowerCase(Locale.ROOT);
            if (f.isFile() && (n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".png")
                    || n.endsWith(".webp"))) {
                out.add(f);
            }
        }
    }

    File wallpaper() {
        List<File> pool = wallpapers();
        if (!pool.isEmpty()) {
            long now = System.currentTimeMillis();
            long step;
            String mode = get(ROTATE);
            if ("daytime".equals(mode)) {
                int period = period();
                List<File> fit = forPeriod(pool, period);
                if (fit == null) {
                    // Keep Options › Next wallpaper working here too.
                    int n = pool.size();
                    return pool.get(((period + offset()) % n + n) % n);
                }
                if (!fit.isEmpty()) pool = fit;
                mode = "visit";
            }
            switch (mode) {
                case "visit": step = visits; break;
                case "hourly": step = now / 3_600_000L; break;
                case "daily": step = (now + TimeZone.getDefault().getOffset(now)) / 86_400_000L; break;
                default: step = 0;
            }
            int n = pool.size();
            return pool.get((int) (((step + offset()) % n + n) % n));
        }
        for (String name : new String[] {"wallpaper.jpg", "wallpaper.jpeg", "wallpaper.png", "wallpaper.webp"}) {
            File f = new File(dir, name);
            if (f.isFile()) return f;
            if (shared != null) {
                File s = new File(shared, name);
                if (s.isFile()) return s;
            }
        }
        return null;
    }
}
