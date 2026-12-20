package com.dadu.dvdremote;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Mangal's Control: a big-button remote for Dadu's LG DVD player.
 *
 * Every label exists in English and Hindi; the language button in the top bar switches them.
 */
public class MainActivity extends Activity {

    // Colours
    private static final int BG = 0xFF101318;
    private static final int CARD = 0xFF1B2029;
    private static final int BTN = 0xFF2B323E;
    private static final int TEXT = 0xFFF4F6F9;
    private static final int MUTED = 0xFF9AA4B2;
    private static final int GREEN = 0xFF2FA35A;
    private static final int BLUE = 0xFF3474E0;
    private static final int PURPLE = 0xFF7A5BE0;
    private static final int SAFFRON = 0xFFFFA437;
    private static final int ORANGE = 0xFFEE5530;
    private static final int CRIMSON = 0xFFB8163D;
    private static final int AMBER = 0xFFFFC266;
    private static final int GLASS = 0x33FFFFFF;   // see-through white, for buttons on the orange banner

    private IrSender ir;
    private SharedPreferences prefs;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Typeface medium;
    private boolean hindi;

    private TextView status, typedView;
    private LinearLayout tvButtons;
    private ImageView tvChevron;
    private final TextView[] codeButtons = new TextView[IrSender.CODE_SETS];

    private String typed = "";

    /** Picks the English or Hindi text. */
    private String t(String english, String hindiText) {
        return hindi ? hindiText : english;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        medium = Typeface.create("sans-serif-medium", Typeface.NORMAL);
        prefs = getSharedPreferences("remote", MODE_PRIVATE);
        hindi = prefs.getBoolean("hindi", false);
        ir = new IrSender(this);
        ir.setCodeSet(prefs.getInt("codeSet", 0));

        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(14), dp(10), dp(14), dp(28));
        page.addView(buildBanner());
        page.addView(buildPlayer(), gap(14));
        page.addView(buildQuickRow(), gap(14));
        page.addView(buildSongPicker(), gap(14));
        page.addView(buildTvButtons(), gap(14));
        page.addView(buildCodeFixer(), gap(14));
        TextView volume = text(t("Volume: turn the knob on the speaker.",
                "आवाज़ कम-ज़्यादा: स्पीकर का नॉब घुमाएँ।"), 15, MUTED);
        volume.setGravity(Gravity.CENTER);
        page.addView(volume, gap(18));

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.addView(page);

        // Keep content clear of the status bar / gesture bar on newer Android versions.
        scroll.setOnApplyWindowInsetsListener((v, in) -> {
            v.setPadding(in.getSystemWindowInsetLeft(), in.getSystemWindowInsetTop(),
                    in.getSystemWindowInsetRight(), in.getSystemWindowInsetBottom());
            return in.consumeSystemWindowInsets();
        });
        scroll.setClipToPadding(false);
        setContentView(scroll);

        refreshCodeButtons();
        updateTyped();
        if (ir.available()) {
            setStatus(t("Ready. Point the phone at the DVD player.",
                    "तैयार है। फ़ोन को DVD प्लेयर की ओर रखें।"), false);
        } else {
            setStatus(t("This phone has no IR blaster, so it can't control the player.",
                    "इस फ़ोन में IR ब्लास्टर नहीं है, इसलिए यह प्लेयर नहीं चला सकता।"), true);
        }
    }

    // ---------------------------------------------------------------- sections

    /** Orange banner: name, language switch, power, and the song that's playing. */
    private View buildBanner() {
        LinearLayout banner = new LinearLayout(this);
        banner.setOrientation(LinearLayout.VERTICAL);
        banner.setPadding(dp(20), dp(18), dp(16), dp(18));
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{SAFFRON, ORANGE, CRIMSON});
        g.setCornerRadius(dp(28));
        banner.setBackground(g);

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout names = new LinearLayout(this);
        names.setOrientation(LinearLayout.VERTICAL);
        TextView title = text(t("Mangal's Control", "मंगल का कंट्रोल"), 25, Color.WHITE);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        names.addView(title);
        names.addView(text(t("LG DVD player", "LG DVD प्लेयर"), 15, 0xDDFFFFFF));
        top.addView(names, new LinearLayout.LayoutParams(0, -2, 1f));

        TextView lang = text(hindi ? "English" : "हिंदी", 17, Color.WHITE);
        lang.setTypeface(medium);
        lang.setGravity(Gravity.CENTER);
        lang.setPadding(dp(16), 0, dp(16), 0);
        lang.setBackground(states(GLASS, false, 22));
        press(lang, () -> {
            prefs.edit().putBoolean("hindi", !hindi).apply();
            recreate();
        });
        LinearLayout.LayoutParams langLp = new LinearLayout.LayoutParams(-2, dp(44));
        langLp.rightMargin = dp(12);
        top.addView(lang, langLp);

        top.addView(labelled(circle(R.drawable.ic_power, GLASS, 62, 30,
                () -> send(IrSender.POWER, t("Power", "चालू / बंद"))),
                t("Power", "चालू / बंद"), Color.WHITE));
        banner.addView(top);

        status = text("", 16, Color.WHITE);
        status.setPadding(dp(14), dp(10), dp(14), dp(10));
        banner.addView(status, gap(16));
        return banner;
    }

    private View buildPlayer() {
        LinearLayout card = card(null);
        LinearLayout big = new LinearLayout(this);
        big.setGravity(Gravity.CENTER);
        big.addView(labelled(circle(R.drawable.ic_prev, BTN, 78, 38, this::previous),
                t("Previous song", "पिछला गाना"), MUTED), weight());
        big.addView(labelled(circle(R.drawable.ic_play, GREEN, 108, 58, this::play),
                t("Play", "चलाएँ"), TEXT), weight());
        big.addView(labelled(circle(R.drawable.ic_next, BTN, 78, 38, this::next),
                t("Next song", "अगला गाना"), MUTED), weight());
        card.addView(big);

        card.addView(row(
                pill(t("Pause", "थोड़ा रोकें"), R.drawable.ic_pause, BTN,
                        () -> send(IrSender.PAUSE, t("Pause", "थोड़ा रोकें"))),
                pill(t("Stop", "पूरा रोकें"), R.drawable.ic_stop, BTN,
                        () -> send(IrSender.STOP, t("Stop", "पूरा रोकें")))), gap(16));
        card.addView(row(
                pill(t("Rewind", "पीछे करें"), R.drawable.ic_rewind, BTN,
                        () -> send(IrSender.REWIND, t("Rewind", "पीछे करें"))),
                pill(t("Fast forward", "आगे करें"), R.drawable.ic_forward, BTN,
                        () -> send(IrSender.FORWARD, t("Fast forward", "आगे करें")))), gap(10));
        return card;
    }

    private View buildQuickRow() {
        return row(
                tile(t("Open / Close tray", "ट्रे खोलें / बंद"), R.drawable.ic_eject, BTN, this::openClose),
                tile(t("Repeat", "दोहराएँ"), R.drawable.ic_repeat, BTN,
                        () -> send(IrSender.REPEAT, t("Repeat", "दोहराएँ"))),
                tile(t("Change voice", "आवाज़ बदलें"), R.drawable.ic_music, BTN,
                        () -> send(IrSender.AUDIO, t("Change voice / audio", "आवाज़ बदली"))));
    }

    private View buildSongPicker() {
        LinearLayout card = card(null);
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = text(t("Pick a song", "गाना चुनें"), 21, TEXT);
        title.setTypeface(medium);
        top.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));
        typedView = text("", 30, AMBER);
        typedView.setTypeface(Typeface.DEFAULT_BOLD);
        top.addView(typedView);
        card.addView(top);

        card.addView(row(key("1"), key("2"), key("3")), gap(12));
        card.addView(row(key("4"), key("5"), key("6")), gap(10));
        card.addView(row(key("7"), key("8"), key("9")), gap(10));
        TextView delete = pill(t("Delete", "मिटाएँ"), R.drawable.ic_backspace, BTN, () -> {
            if (!typed.isEmpty()) typed = typed.substring(0, typed.length() - 1);
            updateTyped();
        });
        TextView go = pill(t("Play", "चलाएँ"), R.drawable.ic_play, GREEN, () -> {
            if (typed.isEmpty()) {
                setStatus(t("Type a song number first.", "पहले गाने का नंबर दबाएँ।"), true);
            } else {
                playSong(Integer.parseInt(typed));
            }
        });
        card.addView(row(delete, key("0"), go), gap(10));

        // The player's own shuffle knows how many songs each disc has, however many that is.
        card.addView(row(
                pill(t("Shuffle: random songs", "मिक्स: कोई भी गाना"), R.drawable.ic_shuffle, PURPLE,
                        this::shuffle)), gap(14));
        TextView shuffleHint = text(t("With Shuffle on, Next song jumps to a random song. Press again to turn it off.",
                "मिक्स चालू हो तो ‘अगला गाना’ कोई भी गाना चलाएगा। बंद करने के लिए फिर दबाएँ।"), 15, MUTED);
        shuffleHint.setPadding(dp(4), 0, dp(4), 0);
        card.addView(shuffleHint, gap(10));
        return card;
    }

    /** Menu / arrow buttons. They only matter if a TV is connected, so they start folded away. */
    private View buildTvButtons() {
        LinearLayout card = card(null);
        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout names = new LinearLayout(this);
        names.setOrientation(LinearLayout.VERTICAL);
        TextView title = text(t("Menu buttons", "मेनू बटन"), 20, TEXT);
        title.setTypeface(medium);
        names.addView(title);
        names.addView(text(t("Only needed with a TV", "सिर्फ़ TV लगा हो तब"), 14, MUTED));
        header.addView(names, new LinearLayout.LayoutParams(0, -2, 1f));
        tvChevron = new ImageView(this);
        header.addView(tvChevron, new LinearLayout.LayoutParams(dp(36), dp(36)));
        card.addView(header);

        tvButtons = new LinearLayout(this);
        tvButtons.setOrientation(LinearLayout.VERTICAL);
        tvButtons.addView(row(spacer(), arrow(R.drawable.ic_up, IrSender.UP, t("Up", "ऊपर")), spacer()), gap(14));
        tvButtons.addView(row(arrow(R.drawable.ic_left, IrSender.LEFT, t("Left", "बाएँ")), okKey(),
                arrow(R.drawable.ic_right, IrSender.RIGHT, t("Right", "दाएँ"))), gap(10));
        tvButtons.addView(row(spacer(), arrow(R.drawable.ic_down, IrSender.DOWN, t("Down", "नीचे")), spacer()), gap(10));
        tvButtons.addView(row(
                pill(t("Disc menu", "डिस्क मेनू"), R.drawable.ic_menu, BTN,
                        () -> send(IrSender.MENU, t("Disc menu", "डिस्क मेनू"))),
                pill(t("Back", "वापस"), R.drawable.ic_back, BTN,
                        () -> send(IrSender.RETURN, t("Back", "वापस")))), gap(14));
        tvButtons.addView(row(
                pill(t("Title", "टाइटल"), 0, BTN, () -> send(IrSender.TITLE, t("Title", "टाइटल"))),
                pill(t("Setup", "सेटअप"), 0, BTN, () -> send(IrSender.SETUP, t("Setup", "सेटअप")))), gap(10));
        tvButtons.addView(row(
                pill(t("Subtitle", "सबटाइटल"), 0, BTN, () -> send(IrSender.SUBTITLE, t("Subtitle", "सबटाइटल"))),
                pill(t("Info", "जानकारी"), R.drawable.ic_info, BTN,
                        () -> send(IrSender.DISPLAY, t("Info", "जानकारी")))), gap(10));
        card.addView(tvButtons);

        press(header, () -> {
            boolean open = tvButtons.getVisibility() != View.VISIBLE;
            prefs.edit().putBoolean("tvOpen", open).apply();
            showTvButtons(open);
        });
        showTvButtons(prefs.getBoolean("tvOpen", false));
        return card;
    }

    private View buildCodeFixer() {
        LinearLayout card = card(t("Player not responding?", "प्लेयर नहीं सुन रहा?"));
        card.addView(text(t("Tap 1, 2 or 3. The disc tray should open or close. Keep the one that works.",
                "1, 2 या 3 दबाएँ। डिस्क ट्रे खुलनी या बंद होनी चाहिए। जो काम करे, वही रहने दें।"), 15, MUTED));
        LinearLayout codes = new LinearLayout(this);
        for (int i = 0; i < IrSender.CODE_SETS; i++) {
            final int set = i;
            TextView b = text(String.valueOf(i + 1), 22, TEXT);
            b.setTypeface(Typeface.DEFAULT_BOLD);
            b.setGravity(Gravity.CENTER);
            press(b, () -> {
                prefs.edit().putInt("codeSet", set).apply();
                ir.setCodeSet(set);
                refreshCodeButtons();
                send(IrSender.OPEN_CLOSE, t("Testing code ", "कोड जाँच रहे हैं: ") + (set + 1));
            });
            codeButtons[i] = b;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(56), 1f);
            if (i > 0) lp.leftMargin = dp(10);
            codes.addView(b, lp);
        }
        card.addView(codes, gap(12));
        return card;
    }

    // ---------------------------------------------------------------- actions

    private boolean send(int command, String label) {
        if (!ir.available()) {
            setStatus(t("No IR blaster on this phone.", "इस फ़ोन में IR ब्लास्टर नहीं है।"), true);
            return false;
        }
        ir.send(command);
        setStatus("✓  " + label, false);
        return true;
    }

    private void play() {
        send(IrSender.PLAY, t("Play", "चलाएँ"));
    }

    private void next() {
        send(IrSender.NEXT, t("Next song", "अगला गाना"));
    }

    private void previous() {
        send(IrSender.PREV, t("Previous song", "पिछला गाना"));
    }

    private void openClose() {
        send(IrSender.OPEN_CLOSE, t("Open / Close tray", "ट्रे खोलें / बंद"));
    }

    private void shuffle() {
        send(IrSender.RANDOM, t("Shuffle on / off", "मिक्स चालू / बंद"));
    }

    /** Types the song number on the player, then presses Enter. */
    private void playSong(int n) {
        typed = "";
        updateTyped();
        if (!ir.available()) {
            setStatus(t("No IR blaster on this phone.", "इस फ़ोन में IR ब्लास्टर नहीं है।"), true);
            return;
        }
        String digits = String.valueOf(n);
        int[] cmds = new int[digits.length() + 1];
        for (int i = 0; i < digits.length(); i++) {
            cmds[i] = IrSender.digit(digits.charAt(i) - '0');
        }
        cmds[digits.length()] = IrSender.ENTER;
        ir.sendSequence(cmds, 350);
        setStatus(t("✓  Playing song " + n, "✓  गाना " + n + " चल रहा है"), false);
    }

    private void updateTyped() {
        typedView.setText(typed);
    }

    private void showTvButtons(boolean open) {
        tvButtons.setVisibility(open ? View.VISIBLE : View.GONE);
        tvChevron.setImageDrawable(icon(open ? R.drawable.ic_up : R.drawable.ic_down, 32, MUTED));
    }

    private void refreshCodeButtons() {
        int chosen = prefs.getInt("codeSet", 0);
        for (int i = 0; i < codeButtons.length; i++) {
            codeButtons[i].setBackground(states(i == chosen ? BLUE : BTN, false, 16));
        }
    }

    private void setStatus(String msg, boolean warning) {
        status.setText(msg);
        status.setBackground(shape(warning ? 0x66000000 : 0x2A000000, false, 16));
    }

    // ---------------------------------------------------------------- widgets

    private LinearLayout card(String title) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(16), dp(18), dp(16), dp(16));
        c.setBackground(shape(CARD, false, 26));
        if (title != null) {
            TextView t = text(title, 20, TEXT);
            t.setTypeface(medium);
            t.setPadding(0, 0, 0, dp(8));
            c.addView(t);
        }
        return c;
    }

    private LinearLayout row(View... views) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        for (int i = 0; i < views.length; i++) {
            LinearLayout.LayoutParams lp = (views[i].getLayoutParams() instanceof LinearLayout.LayoutParams)
                    ? new LinearLayout.LayoutParams((LinearLayout.LayoutParams) views[i].getLayoutParams())
                    : new LinearLayout.LayoutParams(0, dp(60));
            lp.width = 0;
            lp.weight = 1f;
            if (i > 0) lp.leftMargin = dp(10);
            r.addView(views[i], lp);
        }
        return r;
    }

    /** Wide rounded button: icon + words. */
    private TextView pill(String label, int icon, int color, Runnable action) {
        TextView b = text(label, 18, TEXT);
        b.setTypeface(medium);
        b.setGravity(Gravity.CENTER);
        b.setSingleLine(true);
        b.setEllipsize(TextUtils.TruncateAt.END);
        b.setPadding(dp(10), 0, dp(10), 0);
        if (icon != 0) {
            b.setCompoundDrawables(icon(icon, 24, TEXT), null, null, null);
            b.setCompoundDrawablePadding(dp(8));
        }
        b.setBackground(states(color, false, 18));
        b.setLayoutParams(new LinearLayout.LayoutParams(0, dp(62)));
        press(b, action);
        return b;
    }

    /** Square-ish button: icon on top, words underneath. */
    private TextView tile(String label, int icon, int color, Runnable action) {
        TextView b = text(label, 15, TEXT);
        b.setTypeface(medium);
        b.setGravity(Gravity.CENTER);
        b.setMaxLines(2);
        b.setPadding(dp(6), dp(12), dp(6), dp(10));
        b.setCompoundDrawables(null, icon(icon, 30, TEXT), null, null);
        b.setCompoundDrawablePadding(dp(6));
        b.setBackground(states(color, false, 22));
        b.setLayoutParams(new LinearLayout.LayoutParams(0, dp(100)));
        press(b, action);
        return b;
    }

    /** Round icon button. */
    private ImageView circle(int icon, int color, int sizeDp, int iconDp, Runnable action) {
        ImageView v = new ImageView(this);
        v.setImageDrawable(icon(icon, iconDp, Color.WHITE));
        v.setScaleType(ImageView.ScaleType.CENTER);
        v.setBackground(states(color, true, 0));
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)));
        press(v, action);
        return v;
    }

    /** A button with a caption underneath. */
    private View labelled(View button, String caption, int captionColor) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.addView(button);
        TextView c = text(caption, 15, captionColor);
        c.setGravity(Gravity.CENTER);
        c.setPadding(0, dp(6), 0, 0);
        col.addView(c);
        button.setContentDescription(caption);
        return col;
    }

    private TextView key(final String digit) {
        TextView k = text(digit, 28, TEXT);
        k.setTypeface(medium);
        k.setGravity(Gravity.CENTER);
        k.setBackground(states(BTN, false, 18));
        k.setLayoutParams(new LinearLayout.LayoutParams(0, dp(62)));
        press(k, () -> {
            typed = typed.length() < 3 ? typed + digit : digit;   // up to song 999
            if (typed.equals("0")) typed = "";
            updateTyped();
        });
        return k;
    }

    /** Arrow key with a word under the arrow; keeps sending while held. */
    private TextView arrow(int icon, final int command, final String label) {
        final TextView v = text(label, 14, MUTED);
        v.setGravity(Gravity.CENTER);
        v.setCompoundDrawables(null, icon(icon, 34, TEXT), null, null);
        v.setPadding(0, dp(8), 0, dp(6));
        v.setBackground(states(BTN, false, 18));
        v.setLayoutParams(new LinearLayout.LayoutParams(0, dp(76)));
        final Runnable[] repeater = new Runnable[1];
        v.setOnTouchListener((view, e) -> {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    view.setPressed(true);
                    animatePress(view, true);
                    view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                    send(command, label);
                    repeater[0] = new Runnable() {
                        @Override public void run() {
                            send(command, label);
                            handler.postDelayed(this, 200);
                        }
                    };
                    handler.postDelayed(repeater[0], 500);
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    view.setPressed(false);
                    animatePress(view, false);
                    if (repeater[0] != null) handler.removeCallbacks(repeater[0]);
                    return true;
            }
            return true;
        });
        return v;
    }

    private TextView okKey() {
        TextView ok = text("OK", 24, TEXT);
        ok.setTypeface(Typeface.DEFAULT_BOLD);
        ok.setGravity(Gravity.CENTER);
        ok.setBackground(states(BLUE, false, 18));
        ok.setLayoutParams(new LinearLayout.LayoutParams(0, dp(76)));
        press(ok, () -> send(IrSender.ENTER, "OK"));
        return ok;
    }

    private View spacer() {
        View s = new View(this);
        s.setLayoutParams(new LinearLayout.LayoutParams(0, dp(76)));
        return s;
    }

    // ---------------------------------------------------------------- helpers

    private void press(final View v, final Runnable action) {
        v.setClickable(true);
        v.setOnClickListener(view -> {
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            action.run();
        });
        v.setOnTouchListener((view, e) -> {
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) animatePress(view, true);
            else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) animatePress(view, false);
            return false;
        });
    }

    private void animatePress(View v, boolean down) {
        float s = down ? 0.94f : 1f;
        v.animate().scaleX(s).scaleY(s).setDuration(down ? 70 : 140).start();
    }

    private TextView text(String s, float sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        return t;
    }

    private Drawable icon(int res, int sizeDp, int tint) {
        Drawable d = getDrawable(res).mutate();
        d.setTint(tint);
        d.setBounds(0, 0, dp(sizeDp), dp(sizeDp));
        return d;
    }

    private GradientDrawable shape(int color, boolean oval, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        if (oval) g.setShape(GradientDrawable.OVAL);
        else g.setCornerRadius(dp(radiusDp));
        return g;
    }

    private StateListDrawable states(int color, boolean oval, int radiusDp) {
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_pressed}, shape(pressedColor(color), oval, radiusDp));
        s.addState(new int[]{}, shape(color, oval, radiusDp));
        return s;
    }

    /** A slightly lighter colour for the pressed state (more opaque, for see-through colours). */
    private static int pressedColor(int c) {
        int a = Color.alpha(c);
        if (a < 255) return Color.argb(Math.min(255, a + 0x33), Color.red(c), Color.green(c), Color.blue(c));
        int r = Color.red(c), g = Color.green(c), b = Color.blue(c);
        return Color.rgb(r + (int) ((255 - r) * 0.18f), g + (int) ((255 - g) * 0.18f), b + (int) ((255 - b) * 0.18f));
    }

    private LinearLayout.LayoutParams gap(int dpGap) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(dpGap);
        return lp;
    }

    private LinearLayout.LayoutParams weight() {
        return new LinearLayout.LayoutParams(0, -2, 1f);
    }

    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                getResources().getDisplayMetrics()));
    }
}
