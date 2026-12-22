package tv.dumbtv.home;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.media.tv.TvInputManager;
import android.os.Build;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.FrameLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Every setting is a row: left/right or OK cycles it, and the change is saved at once. */
public final class Options extends Activity {
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;
    private static final int APPS = 0, TILES = 1, APPEARANCE = 2, INPUTS = 3, HOME = 4;
    private static final int[] TITLES = {R.string.row_apps, R.string.section_tiles,
            R.string.options_group_appearance, R.string.row_inputs, R.string.options_group_home};
    private final TextView[] tabs = new TextView[TITLES.length];
    private final ScrollView[] pages = new ScrollView[TITLES.length];
    private final LinearLayout[] lists = new LinearLayout[TITLES.length];
    private final View[] lastFocus = new View[TITLES.length];
    private int selected;

    private final List<Runnable> refreshers = new ArrayList<>();
    private final BackgroundModes backgrounds = new BackgroundModes();
    private Config cfg;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        cfg = Config.get(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(48), dp(32), dp(48), dp(28));
        root.setBackgroundColor(0xFF0C0C0E);

        TextView title = Ui.text(this, 30, Ui.TEXT, Ui.LIGHT);
        title.setText(R.string.options);
        title.setPadding(dp(16), 0, 0, dp(20));
        root.addView(title);
        LinearLayout body = new LinearLayout(this);
        root.addView(body, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout rail = new LinearLayout(this);
        rail.setOrientation(LinearLayout.VERTICAL);
        body.addView(rail, new LinearLayout.LayoutParams(0, -1, 1));
        FrameLayout content = new FrameLayout(this);
        LinearLayout.LayoutParams pane = new LinearLayout.LayoutParams(0, -1, 2.5f);
        pane.leftMargin = dp(20);
        body.addView(content, pane);
        for (int i = 0; i < TITLES.length; i++) {
            final int group = i;
            TextView tab = tabs[i] = label(getString(TITLES[i]));
            tab.setPadding(dp(16), dp(15), dp(16), dp(15));
            tab.setFocusable(true);
            tab.setOnFocusChangeListener((v, has) -> { if (has) select(group); });
            tab.setOnClickListener(v -> { select(group); enter(); });
            rail.addView(tab);
            ScrollView page = pages[i] = new ScrollView(this);
            page.setFocusable(false);
            page.setVisibility(View.GONE);
            LinearLayout rows = lists[i] = new LinearLayout(this);
            rows.setOrientation(LinearLayout.VERTICAL);
            page.addView(rows);
            content.addView(page);
        }

        TvInputManager tv = (TvInputManager) getSystemService(Context.TV_INPUT_SERVICE);
        List<Item> inputs = Catalog.inputs(this, tv);
        Config.Choice startup = inputs.isEmpty() ? null : Input.choice(cfg, inputs);
        Config.Choice idle = inputs.isEmpty() ? null : Input.idleChoice(cfg);

        String media = "/sdcard/Android/media/" + getPackageName() + "/";
        lists[APPS].addView(action(getString(R.string.apps_on_home), () -> pick(Catalog.APPS)));
        addChoices(APPS, Config.ORDER, Config.ALL_APPS);
        addDivider(lists[APPS]);
        lists[APPS].addView(action(getString(R.string.reset_layout), this::reset));
        addHelp(APPS, getString(R.string.reset_message));
        addChoices(TILES, Config.LABELS, Config.TILE_FILL);
        LinearLayout packRow = new LinearLayout(this);
        packRow.setOrientation(LinearLayout.VERTICAL);
        lists[TILES].addView(packRow);
        // Finding the packs opens every theme app's resources: keep it off the UI thread.
        new Thread(() -> {
            Config.Choice packs = IconPack.choice(IconPack.installed(getPackageManager()),
                    getString(R.string.icon_pack_off), getString(R.string.icon_pack_none));
            runOnUiThread(() -> {
                if (!isDestroyed()) {
                    packRow.addView(choice(packs));
                    refresh();
                }
            });
        }, "icon-packs").start();
        addHelp(TILES, getString(R.string.help_icons));
        addChoices(TILES, Config.LAYOUT, Config.TILES, Config.TILE_STYLE);

        addSection(lists[APPEARANCE], R.string.choice_layout);
        addChoices(APPEARANCE, Config.POSITION, Config.ACCENT, Config.CHIPS, Config.LIBRARY);
        addHelp(APPEARANCE, getString(R.string.help_library, Library.FILE, media + Library.DIR + "/"));
        addChoices(APPEARANCE, Config.ART, Config.ART_CLOCK, Config.ART_EVERY, Config.RESTART, Config.MEMORY);
        addSection(lists[APPEARANCE], R.string.choice_background);
        addBackground(lists[APPEARANCE], media);
        if (startup != null) lists[INPUTS].addView(choice(startup));
        if (idle != null) {
            lists[INPUTS].addView(choice(idle));
            addHelp(INPUTS, getString(R.string.help_switch_delay));
        }
        addChoices(INPUTS, Config.INPUTS);
        View pickInputs = action(getString(R.string.inputs_on_home), () -> pick(Catalog.INPUTS));
        lists[INPUTS].addView(pickInputs);
        refreshers.add(() -> {
            boolean shown = "on".equals(cfg.get(Config.INPUTS));
            pickInputs.setEnabled(shown);
            pickInputs.setFocusable(shown);
            pickInputs.setAlpha(shown ? 1f : 0.4f);
        });
        addChoices(INPUTS, Config.SWITCH);
        TextView inputHelp = addHelp(lists[INPUTS], "");
        refreshers.add(() -> {
            String mode = cfg.get(Config.SWITCH);
            inputHelp.setText("tv".equals(mode) ? R.string.help_switch_tv
                    : "home".equals(mode) ? R.string.help_switch_home : R.string.help_switch_auto);
        });
        addChoices(HOME, Config.LOCK, Config.CLOCK);
        lists[HOME].addView(slider(Config.KEEP_SCREEN_ON));
        addHelp(HOME, getString(R.string.help_sleep));
        lists[HOME].addView(action(getString(R.string.export_settings), this::export));
        addHelp(HOME, getString(R.string.help_settings, cfg.dir + "/" + Config.FILE, media));
        lists[HOME].addView(action(getString(R.string.open_amazon_home), () -> {
            Guard.amazon(this);
            finish();
        }));

        addBuildInfo(lists[HOME]);
        select(APPS);
        setContentView(root);
        tabs[APPS].requestFocus();
        refresh();
    }

    private void addChoices(int group, Config.Choice... choices) {
        for (Config.Choice c : choices) lists[group].addView(choice(c));
    }

    private void addHelp(int group, String text) {
        addHelp(lists[group], text);
    }

    private void addBuildInfo(LinearLayout list) {
        TextView build = Ui.text(this, 14, Ui.MUTED, Ui.MEDIUM);
        build.setText(BuildInfo.TEXT + "\n" + getString(R.string.build_device, Build.MANUFACTURER, Build.MODEL));
        build.setLineSpacing(0, 1.4f);
        build.setPadding(dp(16), dp(16), dp(16), dp(16));
        build.setFocusable(true);
        LinearLayout.LayoutParams buildLayout = new LinearLayout.LayoutParams(-1, WRAP);
        buildLayout.topMargin = dp(24);
        build.setLayoutParams(buildLayout);
        build.setBackground(Ui.round(0xFF18181C, dp(8)));
        build.setOnFocusChangeListener((v, focused) -> build.setBackground(Ui.round(
                focused ? (cfg.accent() & 0x00FFFFFF) | 0x33000000 : 0xFF18181C, dp(8))));
        list.addView(build);
    }

    private TextView addHelp(LinearLayout list, String text) {
        TextView help = Ui.text(this, 13, Ui.FAINT, Ui.MEDIUM);
        help.setLineSpacing(0, 1.4f);
        help.setPadding(dp(16), dp(14), dp(16), dp(14));
        help.setFocusable(false);
        help.setText(text);
        list.addView(help);
        return help;
    }

    private static int modeTitle(BackgroundModes.Mode mode) {
        switch (mode) {
            case COLOR: return R.string.bg_mode_color;
            case IMAGE: return R.string.bg_mode_image;
            case VIDEO: return R.string.bg_mode_video;
            case AURORA: return R.string.bg_mode_aurora;
            default: throw new AssertionError(mode);
        }
    }

    private void addBackground(LinearLayout list, String media) {
        View selector = choice(null, getString(R.string.bg_mode),
                () -> getString(modeTitle(BackgroundModes.of(cfg.get(Config.BACKGROUND)))),
                by -> setBackground(backgrounds.stepMode(cfg.get(Config.BACKGROUND), by)));
        list.addView(selector);
        // Build each panel once. GONE removes its rows from both D-pad traversal and accessibility.
        for (BackgroundModes.Mode mode : BackgroundModes.Mode.values()) {
            LinearLayout panel = new LinearLayout(this);
            panel.setOrientation(LinearLayout.VERTICAL);
            list.addView(panel);
            switch (mode) {
                case COLOR:
                    panel.addView(choice(null, getString(R.string.bg_color), () -> {
                        String saved = cfg.get(Config.BACKGROUND);
                        return "adaptive".equals(saved) ? getString(R.string.bg_color_adaptive)
                                : Text.name(this, Config.BACKGROUND, saved);
                    }, this::stepBackgroundVariant));
                    break;
                case IMAGE:
                    panel.addView(choice(null, getString(R.string.bg_image_tint),
                            () -> getString("adaptive-tint".equals(cfg.get(Config.BACKGROUND))
                                    ? R.string.choice_lock_on : R.string.choice_lock_off),
                            this::stepBackgroundVariant));
                    panel.addView(choice(Config.DIM));
                    panel.addView(choice(Config.ROTATE));
                    addHelp(panel, getString(R.string.help_wallpapers, cfg.dir, Config.WALLPAPERS, media));
                    panel.addView(action(getString(R.string.next_wallpaper), () -> {
                        cfg.nextWallpaper();
                        refresh();
                    }));
                    break;
                case VIDEO:
                    panel.addView(choice(Config.DIM));
                    addHelp(panel, getString(R.string.bg_help_video, media));
                    break;
                case AURORA:
                    panel.addView(choice(Config.DIM));
                    break;
            }
            refreshers.add(() -> {
                boolean active = mode == BackgroundModes.of(cfg.get(Config.BACKGROUND));
                if (!active && panel.hasFocus()) selector.requestFocus();
                if (!active && lastFocus[APPEARANCE] != null
                        && lastFocus[APPEARANCE].getParent() == panel) lastFocus[APPEARANCE] = selector;
                panel.setVisibility(active ? View.VISIBLE : View.GONE);
            });
        }
    }

    private boolean stepBackgroundVariant(int by) {
        return setBackground(BackgroundModes.stepVariant(cfg.get(Config.BACKGROUND), by));
    }

    private boolean setBackground(String value) {
        cfg.set(Config.BACKGROUND.key, value);
        refresh();
        return true;
    }

    private void addDivider(LinearLayout list) {
        View rule = new View(this);
        rule.setBackgroundColor(Ui.FAINT);
        LinearLayout.LayoutParams line = new LinearLayout.LayoutParams(-1, dp(1));
        line.setMargins(dp(16), dp(16), dp(16), dp(8));
        list.addView(rule, line);
    }

    private void addSection(LinearLayout list, int title) {
        if (list.getChildCount() != 0) addDivider(list);
        TextView heading = Ui.text(this, 21, Ui.TEXT, Ui.MEDIUM);
        heading.setText(title);
        heading.setPadding(dp(16), dp(4), dp(16), dp(4));
        list.addView(heading);
        View underline = new View(this);
        underline.setBackgroundColor(Ui.MUTED);
        underline.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout track = new LinearLayout(this);
        track.setPadding(dp(16), 0, dp(16), dp(8));
        track.setWeightSum(3f);
        track.addView(underline, new LinearLayout.LayoutParams(0, dp(2), 1f));
        list.addView(track, new LinearLayout.LayoutParams(-1, WRAP));
    }

    private void select(int group) {
        selected = group;
        for (int i = 0; i < tabs.length; i++) {
            pages[i].setVisibility(i == group ? View.VISIBLE : View.GONE);
            tabs[i].setSelected(i == group);
        }
        styleTabs();
    }

    private void styleTabs() {
        for (TextView tab : tabs) Ui.focusStyle(tab, cfg.accent(),
                tab.isSelected() ? Ui.SURFACE : 0x00000000, dp(10));
    }

    private void enter() {
        View target = lastFocus[selected];
        if (target != null && target.requestFocus()) return;
        List<View> rows = lists[selected].getFocusables(View.FOCUS_FORWARD);
        if (!rows.isEmpty()) rows.get(0).requestFocus();
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int key = e.getKeyCode();
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        boolean vertical = key == KeyEvent.KEYCODE_DPAD_UP || key == KeyEvent.KEYCODE_DPAD_DOWN;
        View focus = getCurrentFocus();
        if (tabs[selected] != null && tabs[selected] == focus) {
            // The rows are on the left of the categories in a right-to-left language.
            int inward = tabs[selected].getLayoutDirection() == View.LAYOUT_DIRECTION_RTL
                    ? KeyEvent.KEYCODE_DPAD_LEFT : KeyEvent.KEYCODE_DPAD_RIGHT;
            if (key == inward || key == KeyEvent.KEYCODE_DPAD_CENTER
                    || key == KeyEvent.KEYCODE_ENTER || key == KeyEvent.KEYCODE_NUMPAD_ENTER) {
                // Wait for release so a held entry key cannot edit the newly focused setting.
                if (e.getAction() == KeyEvent.ACTION_UP && !e.isCanceled()) enter();
                return true;
            }
            if (vertical) {
                int next = selected + (key == KeyEvent.KEYCODE_DPAD_UP ? -1 : 1);
                if (down && next >= 0 && next < tabs.length) tabs[next].requestFocus();
                return true;
            }
        } else if (pages[selected] != null && pages[selected].hasFocus()) {
            if (vertical) {
                List<View> rows = lists[selected].getFocusables(View.FOCUS_FORWARD);
                int next = rows.indexOf(focus) + (key == KeyEvent.KEYCODE_DPAD_UP ? -1 : 1);
                if (down && next >= 0 && next < rows.size()) rows.get(next).requestFocus();
                // The first heading cannot take focus: reveal it along with the first row.
                if (down && key == KeyEvent.KEYCODE_DPAD_UP && next <= 0)
                    pages[selected].smoothScrollTo(0, 0);
                if (down && key == KeyEvent.KEYCODE_DPAD_DOWN && next >= rows.size() - 1)
                    pages[selected].smoothScrollTo(0, lists[selected].getHeight());
                return true;
            }
            if (key == KeyEvent.KEYCODE_DPAD_LEFT || key == KeyEvent.KEYCODE_DPAD_RIGHT) {
                // Keep native SeekBar/choice editing, but never let focus escape at an endpoint.
                focus.dispatchKeyEvent(e);
                return true;
            }
        }
        return super.dispatchKeyEvent(e);
    }

    @Override public void onBackPressed() {
        if (pages[selected].hasFocus()) {
            lastFocus[selected] = getCurrentFocus();
            tabs[selected].requestFocus();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        cfg.refresh();
        refresh();
    }

    private void refresh() {
        styleTabs();
        for (Runnable r : refreshers) r.run();
    }

    private View choice(Config.Choice c) {
        return choice(c, Text.title(this, c));
    }

    private View choice(Config.Choice c, String title) {
        return choice(c, title, () -> Text.name(this, c, cfg.get(c)), by -> step(c, by));
    }

    private interface ValueLabel { String get(); }
    private interface Step { boolean move(int by); }

    private View choice(Config.Choice c, String title, ValueLabel current, Step edit) {
        LinearLayout row = row();
        TextView name = label(title);
        TextView value = Ui.text(this, 16, Ui.MUTED, Ui.MEDIUM);
        value.setGravity(Gravity.END);
        row.addView(name, new LinearLayout.LayoutParams(0, WRAP, 1f));
        row.addView(value, new LinearLayout.LayoutParams(WRAP, WRAP));
        row.setOnClickListener(v -> edit.move(1));
        row.setOnKeyListener((v, code, e) -> {
            if (e.getAction() != KeyEvent.ACTION_DOWN) return false;
            if (code == KeyEvent.KEYCODE_DPAD_LEFT) return edit.move(-1);
            if (code == KeyEvent.KEYCODE_DPAD_RIGHT) return edit.move(1);
            return false;
        });
        Runnable show = () -> {
            boolean focused = row.isFocused();
            String text = current.get();
            row.setContentDescription(name.getText() + ": " + text);
            if (c == Config.ACCENT) {
                SpannableString s = new SpannableString("●  " + text);
                s.setSpan(new ForegroundColorSpan(cfg.accent()), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                value.setText(focused ? "‹  " : "");
                value.append(s);
                if (focused) value.append("  ›");
            } else {
                value.setText(focused ? "‹  " + text + "  ›" : text);
            }
            value.setTextColor(focused ? Ui.TEXT : Ui.MUTED);
            boolean off = c != null && (c == Config.SWITCH && "off".equals(cfg.get(Config.INPUTS))
                    || Config.IDLE_INPUT.equals(c.key) && ("home".equals(cfg.get(Config.WAKE_INPUT, "home")) || "off".equals(cfg.get(Config.INPUTS)))
                    || c == Config.ALL_APPS && "on".equals(cfg.get(Config.LOCK)));
            row.setAlpha(off ? 0.4f : 1f);
        };
        row.setOnFocusChangeListener((v, has) -> show.run());
        refreshers.add(show);
        refreshers.add(() -> style(row));
        return row;
    }

    private boolean step(Config.Choice c, int by) {
        int n = c.values.length;
        // Nothing to switch to, as Icon pack with none installed: keep what is saved, so a pack
        // that comes back is still the chosen one.
        if (n < 2) return true;
        int i = Arrays.asList(c.values).indexOf(cfg.get(c));
        cfg.set(c.key, c.values[((i + by) % n + n) % n]);
        refresh();
        if (c == Config.LOCK && "on".equals(cfg.get(c))) {
            Toast.makeText(this, getString(R.string.lock_on, (int) (Home.UNLOCK_MS / 1000)),
                    Toast.LENGTH_LONG).show();
        }
        return true;
    }

    private View slider(Config.Choice c) {
        LinearLayout row = row();
        row.setOrientation(LinearLayout.VERTICAL);
        row.setFocusable(false);
        row.setClickable(false);
        row.setAddStatesFromChildren(true);

        String title = Text.title(this, c);
        LinearLayout header = new LinearLayout(this);
        header.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        header.addView(label(title), new LinearLayout.LayoutParams(0, WRAP, 1f));
        TextView value = Ui.text(this, 16, Ui.TEXT, Ui.MEDIUM);
        header.addView(value);
        row.addView(header, new LinearLayout.LayoutParams(-1, WRAP));

        SeekBar bar = new SeekBar(this);
        bar.setFocusable(true);
        bar.setMax(c.values.length - 1);
        bar.setKeyProgressIncrement(1);
        row.addView(bar, new LinearLayout.LayoutParams(-1, dp(48)));
        Runnable show = () -> {
            String saved = cfg.get(c);
            int idx = Arrays.asList(c.values).indexOf(saved);
            if (bar.getProgress() != idx) bar.setProgress(idx);
            String text = Text.name(this, c, saved);
            value.setText(text);
            bar.setContentDescription(title + ": " + text);
        };
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
                if (fromUser) {
                    cfg.set(c.key, c.values[progress]);
                    show.run();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        bar.setOnClickListener(v -> step(c, 1));
        refreshers.add(show);
        refreshers.add(() -> style(row));
        return row;
    }

    private View action(String text, Runnable run) {
        LinearLayout row = row();
        row.addView(label(text), new LinearLayout.LayoutParams(0, WRAP, 1f));
        TextView chevron = Ui.text(this, 16, Ui.MUTED, Ui.MEDIUM);
        chevron.setText("›");
        row.addView(chevron);
        row.setOnClickListener(v -> run.run());
        row.setContentDescription(text);
        refreshers.add(() -> style(row));
        return row;
    }

    private LinearLayout row() {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setFocusable(true);
        row.setClickable(true);
        row.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, WRAP);
        lp.bottomMargin = dp(4);
        row.setLayoutParams(lp);
        return row;
    }

    private void style(View row) {
        StateListDrawable bg = new StateListDrawable();
        GradientDrawable focused = Ui.round((cfg.accent() & 0x00FFFFFF) | 0x33000000, dp(10));
        focused.setStroke(dp(2), cfg.accent());
        bg.addState(new int[] {android.R.attr.state_focused}, focused);
        bg.addState(new int[0], Ui.round(0x00000000, dp(10)));
        row.setBackground(bg);
    }

    private TextView label(String text) {
        TextView v = Ui.text(this, 16, Ui.TEXT, Ui.MEDIUM);
        v.setText(text);
        return v;
    }

    private void pick(String kind) {
        List<Item> items = Catalog.APPS.equals(kind)
                ? Catalog.apps(this)
                : Catalog.inputs(this, (TvInputManager) getSystemService(Context.TV_INPUT_SERVICE));
        CharSequence[] names = new CharSequence[items.size()];
        boolean[] on = new boolean[items.size()];
        for (int i = 0; i < items.size(); i++) {
            names[i] = Catalog.label(cfg, items.get(i));
            on[i] = Catalog.shown(cfg, kind, items.get(i));
        }
        new AlertDialog.Builder(this, Ui.DIALOG)
                .setTitle(Catalog.APPS.equals(kind) ? R.string.apps_on_home : R.string.inputs_on_home)
                .setMultiChoiceItems(names, on, (d, which, checked) ->
                        Catalog.setShown(cfg, kind, items.get(which), checked))
                .setPositiveButton(R.string.done, null)
                .show();
    }

    private void export() {
        java.io.File copy = cfg.export();
        Toast.makeText(this, copy == null ? getString(R.string.export_failed)
                : getString(R.string.export_done, copy.getPath()), Toast.LENGTH_LONG).show();
    }

    private void reset() {
        new AlertDialog.Builder(this, Ui.DIALOG)
                .setTitle(R.string.reset_title)
                .setMessage(R.string.reset_message)
                .setPositiveButton(R.string.reset, (d, w) -> cfg.removePrefix("name.", "apps.", "inputs.", IconPack.CHOSEN))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private int dp(float v) {
        return Ui.dp(this, v);
    }
}
