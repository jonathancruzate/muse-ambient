package com.jonathancruzate.museambient;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ObjectAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Muse Ambient dashboard face.
 *
 * Design sources: ~/workspace/shield/gemini-dashboard-redesign-consult.md
 * (v0.3 colophon), ~/workspace/shield/gemini-calendar-consult.md (v0.4.0
 * wall calendar), ~/workspace/shield/gemini-overhaul-consult.md (v0.4.4),
 * and the owner-approved Render B mock (v0.5.0,
 * ~/workspace/muse-ambient/renders/render-b-calendar.png).
 *
 * v0.5.0 is the Render B rebuild, ordered after the owner called the
 * v0.4.5 face a mess (muddy brown night inversion, lopsided layout,
 * mid-word truncated labels, dim clipped rail). The light warm paper
 * theme is now THE theme, day and night: the parchment colour swap is
 * gone, and at night the whole face (backdrop and ink together) dims
 * uniformly under a single black veil, so the design never changes,
 * only its brightness. The calendar stays up at night, dimmed with
 * everything else.
 *
 * Layout (panel px; the render is a 1920x1080 mock, doubled): margins
 * x176, left column w1040, right column x1360 w2304. Left: clock hero
 * in Newsreader Light 392 with a Source Sans Medium PM marker, date
 * SemiBold 84, weather 76, a #C9BB9C rule, then NEXT as a real block
 * (tracked umber "NEXT" label over the event title word-wrapped to
 * two lines plus its when-line), then presence lines in the render's
 * form ("Stephany is home", green dot; Daisy likewise, with her note
 * as a quieter extra line). The voice slot (Muse note / Now Playing)
 * keeps the column foot. Right: the month calendar, month in
 * Newsreader 128, full first-event labels word-wrapped to two lines
 * with a "+N more" tally under them (no mid-word truncation), today a
 * filled #24424D tile with paper text, non-month days dimmed, ALL
 * weeks of the month rendered. Bottom: the Muse Dash rail as one
 * clean line per page (tag left, item, "1 / 2" tally right-aligned
 * inside the frame), paging every 20 s with the v0.4.5 fade guards
 * intact (dashFadeGen generation counter, tracked dashFadeAnimator,
 * the swap restores VISIBLE itself).
 *
 * Coordinates in this file are 2160p panel pixels unless a name says
 * otherwise. The Shield UI grid is 1920x1080 at density 320, so a panel
 * length converts to view pixels as panel * density / 4, and a panel
 * font size converts to sp as panel / 4.
 */
public class DashboardView extends FrameLayout {
    private static final int INK = 0x211C15;
    private static final int INK_SOFT = 0x2C2618;
    private static final int SECONDARY = 0x4C4433;
    private static final int MID = 0x5A5142;
    private static final int HEADER = 0x6B6046;
    private static final int FAINT = 0x8A7C5C;
    private static final int DIM_NUM = 0xB3A582;
    private static final int STATUS_INK = 0x3D3627;
    private static final int ACCENT = 0x24424D;
    private static final int NEXT_INK = 0x8A5A2B;
    private static final int HAIRLINE = 0xC9BB9C;
    private static final int HAIRLINE_SOFT = 0xDDD0B2;
    private static final int TILE_PAPER = 0xF4ECDB;
    private static final int DOT_GREEN = 0x3E7D4E;
    private static final int PAPER = 0xEFEAE2;
    private static final int NIGHT_PARCHMENT = 0xB5AA9C;
    private static final int NIGHT_ACCENT = 0x7D9CA8;
    private static final int NIGHT_VEIL = 0x26221E;
    // Uniform night dim: one black veil over the whole face (backdrop
    // included, since the backdrop lives behind this view) at this
    // alpha. Replaces the v0.4.x parchment inversion outright.
    private static final float NIGHT_DIM_ALPHA = 0.48f;

    private static Typeface newsLight72;
    private static Typeface newsRegular36;
    private static Typeface newsRegular28;
    private static Typeface newsItalic28;
    private static Typeface sansRegular;
    private static Typeface sansMedium;
    private static Typeface sansSemiBold;

    private final float density;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final View duskOverlay;
    private final View nightDim;
    private final View datumRule;
    private final LinearLayout clockRow;
    private final TextView clockTv;
    private final TextView meridiemTv;
    private final TextView dateTv;
    private final TextView weatherTv;

    private final LinearLayout nextBlock;
    private final TextView nextLabel;
    private final TextView nextTitle;
    private final LinearLayout statusBlock;

    private final LinearLayout briefBlock;
    private final TextView briefEyebrow;
    private final TextView briefTitle;
    private final List<TextView> briefLines = new ArrayList<TextView>();

    private final View voiceBar;
    private final FrameLayout noteBlock;
    private final TextView noteBody;
    private final TextView noteAttribution;

    private final FrameLayout playingBlock;
    private final TextView playingEyebrow;
    private final TextView playingTrack;
    private final TextView playingArtist;

    private final View railDatum;
    private final LinearLayout railBlock;
    private final TextView dashTag;
    private final TextView dashLine;
    private final TextView dashPageTv;

    private final CalendarGrid calendarView;

    private final FrameLayout notificationBox;
    private final View notificationBar;
    private final TextView notificationCategory;
    private final TextView notificationHeadline;
    private final TextView notificationTime;

    private MuseFeed feed;
    private String weather;
    private boolean liveFeed;
    private boolean messagesEnabled = true;
    private boolean clockEnabled = true;
    private boolean weatherEnabled = true;
    private boolean active;
    private boolean firstRender = true;
    private boolean night;
    private boolean nightInitialized;
    private String lastFeedSignature = "";
    private String lastClock = "";
    private String lastDaisySignature = "";
    private String lastNextSignature = "";
    private long showStartedAt;
    private long nextBriefAt;
    private long briefStartedAt;
    private long briefYieldUntil;
    private boolean briefShowing;
    private String playingText;
    private long playingLastSeenAt;
    private boolean playingShown;
    private boolean noteWanted;
    private boolean dashWanted;
    // Dash rail paging: one line per page (Render B), flipping every
    // DASH_PAGE_MS, evaluated on the 20 s dashboard tick. Opacity
    // only; the tag and the page tally stay put.
    private static final long DASH_PAGE_MS = 20000L;
    private int dashPage;
    private long dashPageSince;
    private boolean dashFading;
    // Bumped by populateDash so a page-swap runnable queued by an
    // older populate cannot resurrect or re-fade the rail afterwards.
    private int dashFadeGen;
    // The rail's in-flight page fade-out, so populateDash can cancel
    // it: left running, its end listener would flip the view to GONE
    // after a re-populate already restored it.
    private ObjectAnimator dashFadeAnimator;
    private boolean modeNightNow;
    private int sunsetMinuteCache = -2;
    private int sunsetDayCache = -1;

    private static class QueuedAlert {
        String text;
        long queuedAt;
        QueuedAlert(String text, long queuedAt) { this.text = text; this.queuedAt = queuedAt; }
    }

    private final ArrayDeque<QueuedAlert> alertQueue = new ArrayDeque<QueuedAlert>();
    private final HashMap<String, Long> alertShownAt = new HashMap<String, Long>();
    private final HashSet<String> alertsPresent = new HashSet<String>();
    private String activeAlert;
    private long activeAlertStartedAt;
    private long activeAlertDeadline;
    private boolean alertFading;

    private static Typeface loadFont(Context c, String path, Typeface fallback) {
        try {
            Typeface t = Typeface.createFromAsset(c.getAssets(), path);
            return t != null ? t : fallback;
        } catch (Exception ignored) {
            return fallback;
        }
    }

    private static void loadFonts(Context c) {
        if (sansRegular != null) return;
        newsLight72 = loadFont(c, "fonts/Newsreader-Light-72.ttf", Typeface.SERIF);
        newsRegular36 = loadFont(c, "fonts/Newsreader-Regular-36.ttf", Typeface.SERIF);
        newsRegular28 = loadFont(c, "fonts/Newsreader-Regular-28.ttf", Typeface.SERIF);
        newsItalic28 = loadFont(c, "fonts/Newsreader-Italic-28.ttf", Typeface.SERIF);
        sansRegular = loadFont(c, "fonts/SourceSans3-Regular.ttf", Typeface.SANS_SERIF);
        sansMedium = loadFont(c, "fonts/SourceSans3-Medium.ttf", Typeface.SANS_SERIF);
        sansSemiBold = loadFont(c, "fonts/SourceSans3-SemiBold.ttf", Typeface.SANS_SERIF);
    }

    public DashboardView(Context c) {
        super(c);
        loadFonts(c);
        density = c.getResources().getDisplayMetrics().density;
        setBackgroundColor(Color.TRANSPARENT);

        duskOverlay = new View(c);
        duskOverlay.setBackgroundColor(0x2A1F16);
        duskOverlay.setAlpha(0f);
        addView(duskOverlay, full());

        // Identity block (Render B geometry): clock hero, top y150.
        clockRow = new LinearLayout(c);
        clockRow.setOrientation(LinearLayout.HORIZONTAL);
        clockRow.setBaselineAligned(true);
        clockTv = text(c, newsLight72, 392, ink(0.96f));
        clockTv.setLineSpacing(0f, 372f / 392f);
        clockTv.setLetterSpacing(-0.02f);
        clockTv.setSingleLine(true);
        clockRow.addView(clockTv, new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        meridiemTv = text(c, sansMedium, 88, col(MID, 1f));
        meridiemTv.setLetterSpacing(0.04f);
        meridiemTv.setSingleLine(true);
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        mp.leftMargin = P(24);
        mp.gravity = Gravity.BOTTOM;
        clockRow.addView(meridiemTv, mp);
        // v0.5.2 fix (owner photo, 2026-11-30): the AM/PM marker was clipped
        // to a sliver. Newsreader figures are tabular, so every two-digit
        // hour measures the same: digits advance 1008 + margin 24 + meridiem
        // 122 = 1154 panel px, but the row was only 1040 wide, so the
        // meridiem fell outside the row's bounds and was clipped at its
        // right edge (only the P stem showed at 11:35 PM). The row now runs
        // the full left-column width to the right column at x1360 (1184),
        // and child clipping is off so the marker can never clip again.
        clockRow.setClipChildren(false);
        setClipChildren(false);
        addView(clockRow, at(176, 150, 1184, 380));

        dateTv = text(c, sansSemiBold, 84, ink(0.96f));
        dateTv.setSingleLine(true);
        dateTv.setEllipsize(TextUtils.TruncateAt.END);
        addView(dateTv, at(176, 566, 1040, 104));

        weatherTv = text(c, sansRegular, 76, col(SECONDARY, 1f));
        weatherTv.setSingleLine(true);
        weatherTv.setEllipsize(TextUtils.TruncateAt.END);
        addView(weatherTv, at(176, 682, 1040, 92));

        // The rule under the identity block (render: #C9BB9C, 2 px at
        // 1080p, so 4 panel px, full column width).
        datumRule = new View(c);
        datumRule.setBackgroundColor(col(HAIRLINE, 1f));
        addView(datumRule, at(176, 846, 1040, 4));

        // NEXT as a real block: tracked umber label, then the event
        // as title line(s) plus its when-line, Source Sans Medium 88.
        nextBlock = new LinearLayout(c);
        nextBlock.setOrientation(LinearLayout.VERTICAL);
        nextLabel = text(c, sansSemiBold, 52, col(NEXT_INK, 1f));
        nextLabel.setText("NEXT");
        nextLabel.setLetterSpacing(0.15f);
        nextLabel.setLineSpacing(0f, 64f / 52f);
        nextBlock.addView(nextLabel, new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        nextTitle = text(c, sansMedium, 88, ink(0.96f));
        nextTitle.setLineSpacing(0f, 101f / 88f);
        nextTitle.setMaxLines(3);
        nextTitle.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams ntp2 = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        ntp2.topMargin = P(16);
        nextBlock.addView(nextTitle, ntp2);
        nextBlock.setVisibility(GONE);
        addView(nextBlock, at(176, 894, 1040, 390));

        // Presence lines, rebuilt by populateLedger: a dot and a line
        // of text each ("Stephany is home"), the render's status form.
        statusBlock = new LinearLayout(c);
        statusBlock.setOrientation(LinearLayout.VERTICAL);
        statusBlock.setVisibility(GONE);
        addView(statusBlock, at(176, 1337, 1040, 320));

        // Wall calendar (Render B geometry), right column: block
        // x1360 y144 w2304. Drawn by CalendarGrid.
        calendarView = new CalendarGrid(c);
        addView(calendarView, at(1360, 144, 2304, 1700));

        // Daily Brief broadside: replaces the ledger, status, voice
        // slot, calendar and rail under the pinned identity block.
        briefBlock = new LinearLayout(c);
        briefBlock.setOrientation(LinearLayout.VERTICAL);
        briefEyebrow = text(c, sansSemiBold, 48, accent(0.90f));
        briefEyebrow.setText("DAILY BRIEF");
        briefEyebrow.setLetterSpacing(0.16f);
        briefEyebrow.setLineSpacing(0f, 56f / 48f);
        briefBlock.addView(briefEyebrow, new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        briefTitle = text(c, newsRegular36, 92, ink(0.96f));
        briefTitle.setLineSpacing(0f, 106f / 92f);
        briefTitle.setLetterSpacing(-0.01f);
        briefTitle.setMaxLines(2);
        briefTitle.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams bt = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        bt.topMargin = P(24);
        briefBlock.addView(briefTitle, bt);
        for (int i = 0; i < 4; i++) {
            TextView line = text(c, sansRegular, 68, ink(0.88f));
            line.setLineSpacing(0f, 94f / 68f);
            line.setMaxLines(2);
            line.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            lp.topMargin = P(i == 0 ? 36 : 12);
            briefBlock.addView(line, lp);
            briefLines.add(line);
        }
        briefBlock.setVisibility(GONE);
        briefBlock.setAlpha(0f);
        addView(briefBlock, at(176, 850, 2400, 700));

        // Voice slot at the foot of the left column: one accent bar
        // serves the Muse note (idle) and Now Playing (playing); the
        // Dash rail is never interrupted by either.
        voiceBar = new View(c);
        voiceBar.setBackgroundColor(accent(0.90f));
        voiceBar.setVisibility(GONE);
        addView(voiceBar, at(176, 1708, 4, 216));

        noteBlock = new FrameLayout(c);
        noteBody = text(c, newsItalic28, 64, ink(0.92f));
        noteBody.setLineSpacing(0f, 76f / 64f);
        noteBody.setMaxLines(2);
        noteBody.setEllipsize(TextUtils.TruncateAt.END);
        noteBlock.addView(noteBody, new FrameLayout.LayoutParams(P(1008), LayoutParams.WRAP_CONTENT));
        noteAttribution = text(c, sansSemiBold, 40, accent(0.88f));
        noteAttribution.setText("MUSE");
        noteAttribution.setLetterSpacing(0.16f);
        FrameLayout.LayoutParams na = new FrameLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        na.topMargin = P(150);
        noteBlock.addView(noteAttribution, na);
        noteBlock.setVisibility(GONE);
        noteBlock.setAlpha(0f);
        addView(noteBlock, at(208, 1700, 1008, 236));

        playingBlock = new FrameLayout(c);
        playingEyebrow = text(c, sansSemiBold, 44, accent(0.90f));
        playingEyebrow.setText("NOW PLAYING");
        playingEyebrow.setLetterSpacing(0.14f);
        playingBlock.addView(playingEyebrow, new FrameLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        playingTrack = text(c, newsRegular36, 68, ink(0.96f));
        playingTrack.setLineSpacing(0f, 76f / 68f);
        playingTrack.setSingleLine(true);
        playingTrack.setEllipsize(TextUtils.TruncateAt.END);
        FrameLayout.LayoutParams pt = new FrameLayout.LayoutParams(P(1008), LayoutParams.WRAP_CONTENT);
        pt.topMargin = P(56);
        playingBlock.addView(playingTrack, pt);
        playingArtist = text(c, sansRegular, 60, ink(0.82f));
        playingArtist.setLineSpacing(0f, 68f / 60f);
        playingArtist.setSingleLine(true);
        playingArtist.setEllipsize(TextUtils.TruncateAt.END);
        FrameLayout.LayoutParams pa = new FrameLayout.LayoutParams(P(1008), LayoutParams.WRAP_CONTENT);
        pa.topMargin = P(136);
        playingBlock.addView(playingArtist, pa);
        playingBlock.setVisibility(GONE);
        playingBlock.setAlpha(0f);
        // Height 236, not 190: the artist line sits at topMargin 136
        // with a 68 line height (204 total, plus font padding), so a
        // 190-tall block clipped its descenders against the block's
        // bottom edge (owner photo, 2026-11-29: "A Journey Through
        // Cinema" cut off). 1700 + 236 = 1936 stays above the rail
        // datum at 1948.
        addView(playingBlock, at(208, 1700, 1008, 236));

        // The Muse Dash rail (Render B): a full-width hairline, then
        // ONE clean line: accent tag, the item, and the page tally
        // right-aligned inside the frame. Sized so nothing can clip
        // at the bottom edge (content 1992..2076 of 2160).
        railDatum = new View(c);
        railDatum.setBackgroundColor(col(HAIRLINE, 1f));
        railDatum.setVisibility(GONE);
        addView(railDatum, at(176, 1948, 3488, 4));

        railBlock = new LinearLayout(c);
        railBlock.setOrientation(LinearLayout.HORIZONTAL);
        railBlock.setBaselineAligned(true);
        dashTag = text(c, sansSemiBold, 52, accent(1f));
        dashTag.setText("MUSE DASH");
        dashTag.setLetterSpacing(0.115f);
        dashTag.setSingleLine(true);
        railBlock.addView(dashTag, new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        dashLine = text(c, sansMedium, 72, col(INK_SOFT, 1f));
        dashLine.setLineSpacing(0f, 84f / 72f);
        dashLine.setSingleLine(true);
        dashLine.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(P(2350), LayoutParams.WRAP_CONTENT);
        dlp.leftMargin = P(56);
        railBlock.addView(dashLine, dlp);
        railBlock.setVisibility(GONE);
        addView(railBlock, at(176, 1992, 2900, 84));

        dashPageTv = text(c, sansRegular, 56, col(FAINT, 1f));
        dashPageTv.setLineSpacing(0f, 68f / 56f);
        dashPageTv.setSingleLine(true);
        dashPageTv.setGravity(Gravity.RIGHT);
        dashPageTv.setVisibility(GONE);
        addView(dashPageTv, at(3224, 2000, 440, 68));

        // The uniform night dim: a single black veil above every
        // dashboard element (and above the plaster backdrop behind
        // this view), below only the notification box. At night the
        // whole face scales down in brightness; nothing recolours.
        nightDim = new View(c);
        nightDim.setBackgroundColor(Color.BLACK);
        nightDim.setAlpha(0f);
        addView(nightDim, full());

        // Rare notification: warm paper veil and one slate teal bar.
        notificationBox = new FrameLayout(c);
        notificationBox.setBackgroundColor(Color.argb(143, Color.red(PAPER), Color.green(PAPER), Color.blue(PAPER)));
        notificationBox.setVisibility(GONE);
        notificationBox.setAlpha(0f);
        notificationBar = new View(c);
        notificationBar.setBackgroundColor(accent(0.90f));
        // NOT MATCH_PARENT height: a match-parent child inside the
        // wrap-content notification box stretches the box to full height
        // during FrameLayout measurement (found on device). The bar gets
        // a provisional fixed height and is resized to the box's measured
        // height in showAlert once the text has laid out.
        FrameLayout.LayoutParams barParams = new FrameLayout.LayoutParams(P(4), P(200));
        notificationBox.addView(notificationBar, barParams);
        LinearLayout notificationText = new LinearLayout(c);
        notificationText.setOrientation(LinearLayout.VERTICAL);
        notificationCategory = text(c, sansSemiBold, 44, accent(0.92f));
        notificationCategory.setLetterSpacing(0.16f);
        notificationCategory.setSingleLine(true);
        notificationText.addView(notificationCategory, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        notificationHeadline = text(c, sansMedium, 58, ink(0.94f));
        notificationHeadline.setLineSpacing(0f, 74f / 58f);
        notificationHeadline.setMaxLines(2);
        notificationHeadline.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams nh = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        nh.topMargin = P(6);
        notificationText.addView(notificationHeadline, nh);
        notificationTime = text(c, sansRegular, 46, ink(0.72f));
        notificationTime.setText("Just now");
        notificationTime.setLetterSpacing(0.01f);
        LinearLayout.LayoutParams ntp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        ntp.topMargin = P(4);
        notificationText.addView(notificationTime, ntp);
        FrameLayout.LayoutParams textParams = new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        textParams.leftMargin = P(40);
        textParams.rightMargin = P(40);
        textParams.topMargin = P(32);
        textParams.bottomMargin = P(32);
        notificationBox.addView(notificationText, textParams);
        FrameLayout.LayoutParams boxParams = new FrameLayout.LayoutParams(P(920), LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.RIGHT);
        boxParams.topMargin = P(220);
        boxParams.rightMargin = P(176);
        addView(notificationBox, boxParams);
    }

    private TextView text(Context c, Typeface typeface, int sizePanel, int color) {
        TextView t = new TextView(c);
        configure(t, typeface, sizePanel, color, Math.round(sizePanel * 1.24f));
        return t;
    }

    private void configure(TextView t, Typeface typeface, int sizePanel, int color, int linePanel) {
        t.setTypeface(typeface);
        t.setTextSize(sizePanel / 4f);
        t.setTextColor(color);
        t.setShadowLayer(0f, 0f, 0f, Color.TRANSPARENT);
        t.setIncludeFontPadding(false);
        if (sizePanel > 0) t.setLineSpacing(0f, linePanel / (float) sizePanel);
    }

    private int P(double panel) {
        return (int) Math.round(panel * density / 4.0);
    }

    private LayoutParams full() {
        return new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT);
    }

    private LayoutParams at(int xPanel, int yPanel, int wPanel, int hPanel) {
        LayoutParams lp = new LayoutParams(P(wPanel), P(hPanel), Gravity.TOP | Gravity.LEFT);
        lp.leftMargin = P(xPanel);
        lp.topMargin = P(yPanel);
        return lp;
    }

    private static int col(int base, float opacity) {
        return Color.argb(Math.round(opacity * 255f), Color.red(base), Color.green(base), Color.blue(base));
    }

    private static int ink(float opacity) {
        return col(INK, opacity);
    }

    private static int accent(float opacity) {
        return col(ACCENT, opacity);
    }

    private static int parchment(float opacity) {
        return col(NIGHT_PARCHMENT, opacity);
    }

    private static int nightAccent(float opacity) {
        return col(NIGHT_ACCENT, opacity);
    }

    private static int tilePaper(float opacity) {
        return col(TILE_PAPER, opacity);
    }

    public void onShow(MuseFeed newFeed, String newWeather, boolean isLiveFeed,
                       boolean showMessages, boolean showClock, boolean showWeather) {
        active = true;
        long now = System.currentTimeMillis();
        showStartedAt = now;
        nextBriefAt = now + 300000L;
        briefShowing = false;
        briefStartedAt = 0L;
        briefYieldUntil = 0L;
        dashPage = 0;
        dashPageSince = now;
        dashFading = false;
        firstRender = true;
        nightInitialized = false;
        setFeed(newFeed, newWeather, isLiveFeed, showMessages, showClock, showWeather);
        pumpAlerts();
    }

    public void onHide() {
        active = false;
        handler.removeCallbacksAndMessages(null);
        hideNotificationNow();
    }

    public void stop() {
        onHide();
    }

    public void setWeather(String newWeather) {
        weather = newWeather;
        updateTimeAndEnvironment();
        renderPlaying(false);
    }

    public void setFeed(MuseFeed newFeed, String newWeather, boolean isLiveFeed,
                        boolean showMessages, boolean showClock, boolean showWeather) {
        feed = newFeed;
        weather = newWeather;
        liveFeed = isLiveFeed;
        messagesEnabled = showMessages;
        clockEnabled = showClock;
        weatherEnabled = showWeather;
        updateTimeAndEnvironment();

        String daisySig = daisySignature();
        String nextSig = nextSignature();
        if (!firstRender && briefShowing && (!daisySig.equals(lastDaisySignature) || !nextSig.equals(lastNextSignature))) {
            briefYieldUntil = System.currentTimeMillis() + 60000L;
        }
        lastDaisySignature = daisySig;
        lastNextSignature = nextSig;

        String signature = feedSignature();
        offerNewAlerts();
        if (active) pumpAlerts();
        if (signature.equals(lastFeedSignature) && !firstRender) {
            refreshBriefRotation();
            return;
        }
        lastFeedSignature = signature;
        if (firstRender) {
            populateDynamic();
            firstRender = false;
        } else {
            fadeDynamicOutAndPopulate();
        }
        refreshBriefRotation();
    }

    public void tick() {
        if (!active) return;
        updateTimeAndEnvironment();
        refreshBriefRotation();
        renderPlaying(false);
        refreshDashPage();
    }

    private String feedSignature() {
        if (feed == null) return "null";
        StringBuilder s = new StringBuilder();
        s.append(nz(feed.houseMode)).append('|').append(join(feed.whoHome)).append('|')
                .append(nz(feed.daisyStatus)).append('|').append(nz(feed.daisyNote)).append('|')
                .append(nz(feed.nextEventTitle)).append('|').append(nz(feed.nextEventTime)).append('|')
                .append(nz(feed.nowPlaying)).append('|').append(nz(feed.messageText)).append('|')
                .append(nz(feed.briefTitle)).append('|').append(join(feed.briefLines)).append('|')
                .append(nz(feed.calendarMonth)).append('|').append(nz(feed.calendarCompiledAt)).append('|')
                .append(nz(feed.dashCompiledAt)).append('|').append(join(feed.dashLines)).append('|');
        if (feed.calendarTotals != null) {
            java.util.TreeMap<Integer, Integer> sorted = new java.util.TreeMap<Integer, Integer>(feed.calendarTotals);
            for (java.util.Map.Entry<Integer, Integer> e : sorted.entrySet()) {
                s.append(e.getKey()).append(':').append(e.getValue()).append(',');
            }
        }
        return s.toString();
    }

    private String daisySignature() {
        return feed == null ? "" : nz(feed.daisyStatus) + "|" + nz(feed.daisyNote);
    }

    private String nextSignature() {
        return feed == null ? "" : nz(feed.nextEventTitle) + "|" + nz(feed.nextEventTime);
    }

    private void fadeDynamicOutAndPopulate() {
        final View[] views = new View[]{nextBlock, statusBlock, voiceBar, noteBlock,
                playingBlock, railDatum, railBlock, dashPageTv, calendarView};
        for (View v : views) {
            if (v.getVisibility() == VISIBLE) {
                ObjectAnimator a = ObjectAnimator.ofFloat(v, "alpha", v.getAlpha(), 0f);
                a.setDuration(450);
                a.start();
            }
        }
        handler.postDelayed(new Runnable() {
            public void run() {
                if (!active) return;
                populateDynamic();
                View[] after = new View[]{nextBlock, statusBlock, voiceBar, noteBlock,
                        playingBlock, railDatum, railBlock, dashPageTv, calendarView};
                for (View v : after) {
                    if (v.getVisibility() == VISIBLE && !briefShowing) {
                        ObjectAnimator a = ObjectAnimator.ofFloat(v, "alpha", 0f, 1f);
                        a.setDuration(650);
                        a.start();
                    }
                }
            }
        }, 550L);
    }

    private void populateDynamic() {
        populateLedger();
        populateNote();
        populateDash();
        populateBrief();
        renderPlaying(true);
        applyPalette();
    }

    /** The left column under the rule: the NEXT block and the
     *  presence lines. Same content day and night in v0.5.0 (night
     *  only dims), so the wall never empties after dark. */
    private void populateLedger() {
        boolean stale = feedStale();
        boolean showNext = false;
        ArrayList<StatusLine> lines = new ArrayList<StatusLine>();
        if (feed != null && !briefShowing) {
            if (!stale && feed.nextEventTitle != null && !feed.nextEventTitle.trim().isEmpty()) {
                buildNextText();
                showNext = true;
            }
            lines = buildStatusLines();
        }
        nextBlock.setVisibility(showNext ? VISIBLE : GONE);
        statusBlock.removeAllViews();
        for (StatusLine line : lines) {
            statusBlock.addView(makeStatusRow(line));
        }
        statusBlock.setVisibility(!lines.isEmpty() ? VISIBLE : GONE);
    }

    /** NEXT (Render B): the title word-wrapped to at most two lines
     *  at the full column width, then the when on its own line. No
     *  mid-word truncation: the wrap breaks on spaces and only the
     *  final overflow line sheds whole words before the ellipsis. */
    private void buildNextText() {
        String title = feed.nextEventTitle.trim();
        String time = feed.nextEventTime == null ? "" : feed.nextEventTime.trim();
        String wrapped = wrapWords(title, nextTitle.getPaint(), P(1040), 2);
        nextTitle.setText(time.isEmpty() ? wrapped : wrapped + "\n" + time);
    }

    /** Greedy word wrap against a paint: returns the text with \n
     *  breaks, at most maxLines lines. Overflow sheds whole trailing
     *  words and ends the last line with an ellipsis; a single word
     *  longer than the line is the only case cut mid-word. */
    private static String wrapWords(String text, Paint paint, int widthPx, int maxLines) {
        String[] words = text.trim().split("\\s+");
        ArrayList<String> lines = new ArrayList<String>();
        String cur = "";
        int wi = 0;
        while (wi < words.length) {
            String trial = cur.isEmpty() ? words[wi] : cur + " " + words[wi];
            if (paint.measureText(trial) <= widthPx || cur.isEmpty()) {
                cur = trial;
                wi++;
            } else {
                lines.add(cur);
                cur = "";
                if (lines.size() == maxLines) break;
            }
        }
        boolean overflow = wi < words.length;
        if (!overflow && !cur.isEmpty()) lines.add(cur);
        if (lines.isEmpty()) lines.add(cur);
        if (overflow) {
            String last = lines.get(lines.size() - 1);
            while (last.contains(" ") && paint.measureText(last + "\u2026") > widthPx) {
                last = last.substring(0, last.lastIndexOf(' ')).trim();
            }
            while (last.length() > 1 && paint.measureText(last + "\u2026") > widthPx) {
                last = last.substring(0, last.length() - 1);
            }
            lines.set(lines.size() - 1, last + "\u2026");
        }
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) out.append('\n');
            out.append(lines.get(i));
        }
        return out.toString();
    }

    /** Presence in the render's form: "<Name> is home" per person
     *  home, then Daisy's line, then her note as a quieter line when
     *  there is room. At most three lines: names cap at two when
     *  Daisy has a line, and the note is the first thing dropped. */
    private ArrayList<StatusLine> buildStatusLines() {
        ArrayList<StatusLine> lines = new ArrayList<StatusLine>();
        ArrayList<StatusLine> names = new ArrayList<StatusLine>();
        if (feed.whoHome != null) {
            for (String raw : feed.whoHome) {
                String name = raw == null ? "" : raw.trim();
                if (!name.isEmpty()) names.add(new StatusLine(DOT_GREEN, name + " is home", false));
            }
        }
        StatusLine daisyLine = null;
        StatusLine daisyNote = null;
        boolean daisyPresent = (feed.daisyStatus != null && !feed.daisyStatus.trim().isEmpty())
                || (feed.daisyNote != null && !feed.daisyNote.trim().isEmpty());
        if (daisyPresent) {
            boolean away = isDaisyAway();
            String status = nz(feed.daisyStatus).trim();
            String text = null;
            if (away) text = "Daisy is away";
            else if ("Home".equalsIgnoreCase(status)) text = "Daisy is home";
            else if (!status.isEmpty()) text = "Daisy \u00B7 " + status;
            if (text != null) daisyLine = new StatusLine(away ? NEXT_INK : DOT_GREEN, text, false);
            String note = nz(feed.daisyNote).trim();
            if (!note.isEmpty()) daisyNote = new StatusLine(0, note, true);
        }
        int nameCap = daisyLine != null ? 2 : 3;
        for (int i = 0; i < names.size() && i < nameCap; i++) lines.add(names.get(i));
        if (daisyLine != null) lines.add(daisyLine);
        if (daisyNote != null && lines.size() < 3) lines.add(daisyNote);
        return lines;
    }

    private View makeStatusRow(StatusLine line) {
        Context c = getContext();
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        if (!line.note) {
            Dot dot = new Dot(c, line.dotColor);
            row.addView(dot, new LinearLayout.LayoutParams(P(28), P(28)));
        }
        TextView t = text(c, line.note ? sansRegular : sansMedium, line.note ? 60 : 68,
                line.note ? col(HEADER, 1f) : col(STATUS_INK, 1f));
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setText(line.text);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        tp.leftMargin = P(line.note ? 52 : 24);
        row.addView(t, tp);
        return row;
    }

    private boolean isDaisyAway() {
        String s = (nz(feed.daisyStatus) + " " + nz(feed.daisyNote)).toLowerCase(Locale.US);
        return s.contains("away") || s.contains(" out") || s.startsWith("out") || s.contains("walker")
                || s.contains("walking") || s.contains("daycare") || s.contains("boarding")
                || s.contains("groom") || s.contains("vet");
    }

    private void populateNote() {
        noteWanted = messagesEnabled && feed != null && feed.messageActive();
        if (noteWanted) noteBody.setText(feed.messageText.trim());
        refreshVoice(false);
    }

    /** Voice slot arbitration: Now Playing preempts the Muse note
     *  outright (renderPlaying owns that timing, including the 20 s
     *  grace); otherwise the note holds the slot when one is live.
     *  The Dash rail is not part of this arbitration. */
    private void refreshVoice(boolean animate) {
        if (briefShowing) return;
        boolean noteShow = noteWanted && !playingShown;
        if (animate) {
            if (noteShow && noteBlock.getVisibility() != VISIBLE) {
                noteBlock.setVisibility(VISIBLE);
                noteBlock.setAlpha(0f);
            }
            fadeView(noteBlock, noteShow, 600);
        } else {
            noteBlock.setVisibility(noteShow ? VISIBLE : GONE);
            noteBlock.setAlpha(noteShow ? 1f : 0f);
        }
        refreshVoiceBar();
    }

    private void refreshVoiceBar() {
        if (briefShowing) return;
        voiceBar.setVisibility(playingShown || noteBlock.getVisibility() == VISIBLE
                ? VISIBLE : GONE);
    }

    /** The Muse Dash rail (Render B): ONE line per page in the
     *  render's style, tag left, tally right, paging through the
     *  feed's lines one at a time. Wanted at night too (it dims with
     *  the whole face now). With no items the whole rail, datum
     *  included, dissolves to bare plaster. */
    private void populateDash() {
        dashWanted = feed != null && feed.hasDash();
        dashPage = 0;
        dashPageSince = System.currentTimeMillis();
        dashFading = false;
        // Invalidate any page-swap runnable still queued from the
        // previous populate, and pin alpha back to full: a fade-out
        // interrupted by this re-populate could otherwise leave the
        // line at alpha 0 (or GONE via the fade listener) with the
        // new page's text never drawn.
        dashFadeGen++;
        if (dashFadeAnimator != null) {
            dashFadeAnimator.cancel();
            dashFadeAnimator = null;
        }
        dashLine.setAlpha(1f);
        if (!dashWanted) {
            if (!briefShowing) {
                railDatum.setVisibility(GONE);
                railBlock.setVisibility(GONE);
                dashPageTv.setVisibility(GONE);
            }
            return;
        }
        showDashPage(0);
        if (!briefShowing) {
            railDatum.setVisibility(VISIBLE);
            railBlock.setVisibility(VISIBLE);
            dashPageTv.setVisibility(dashPageCount() > 1 ? VISIBLE : GONE);
        }
    }

    private int dashPageCount() {
        if (!dashWanted || feed == null) return 0;
        return feed.dashLines.size();
    }

    private void showDashPage(int page) {
        int n = feed.dashLines.size();
        if (page >= 0 && page < n) {
            dashLine.setText(feed.dashLines.get(page));
        }
        int pages = dashPageCount();
        dashPageTv.setText(pages > 1 ? (page + 1) + " / " + pages : "");
    }

    /** Rail paging, evaluated on the 20 s dashboard tick: a 300 ms
     *  fade out, swap the line, 300 ms back in. Opacity only; the
     *  tag and tally stay put (the tally text swaps with the page). */
    private void refreshDashPage() {
        if (!dashWanted || briefShowing || dashFading
                || railBlock.getVisibility() != VISIBLE) return;
        int pages = dashPageCount();
        if (pages < 2) return;
        long now = System.currentTimeMillis();
        if (now - dashPageSince < DASH_PAGE_MS) return;
        dashPageSince = now;
        dashPage = (dashPage + 1) % pages;
        dashFading = true;
        final int target = dashPage;
        final int gen = dashFadeGen;
        // Same animation fadeView(v, false, 300) runs, but tracked in
        // dashFadeAnimator so populateDash can cancel it mid-flight.
        if (dashFadeAnimator != null) dashFadeAnimator.cancel();
        dashFadeAnimator = ObjectAnimator.ofFloat(dashLine, "alpha", dashLine.getAlpha(), 0f);
        dashFadeAnimator.setDuration(300);
        dashFadeAnimator.setInterpolator(new PathInterpolator(0.22f, 1f, 0.36f, 1f));
        dashFadeAnimator.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (dashLine.getAlpha() == 0f) dashLine.setVisibility(GONE);
            }
        });
        dashFadeAnimator.start();
        handler.postDelayed(new Runnable() {
            public void run() {
                if (!active || briefShowing || gen != dashFadeGen) { dashFading = false; return; }
                // Cancel the fade-out before restoring visibility: on
                // a busy dream UI thread its final frame (and the
                // GONE-setting end listener) can land after this swap
                // runs, re-hiding the line behind the fade-in. After
                // cancel() returns, no stale listener can fire.
                if (dashFadeAnimator != null) {
                    dashFadeAnimator.cancel();
                    dashFadeAnimator = null;
                }
                showDashPage(target);
                // fadeView's fade-out listener flips the view to GONE
                // when alpha reaches 0 (~300 ms, just before this swap
                // runs), and a plain fade-in only animates alpha:
                // without restoring VISIBLE here the fade-in plays on
                // a GONE view and the line never draws again (the
                // v0.4.4 bug, fixed in v0.4.5 and preserved here).
                // Every fade-in call site restores VISIBLE itself.
                dashLine.setVisibility(VISIBLE);
                fadeView(dashLine, true, 300);
                handler.postDelayed(new Runnable() {
                    public void run() { dashFading = false; }
                }, 320L);
            }
        }, 320L);
    }

    private void populateBrief() {
        if (feed == null || !feed.hasBrief()) {
            briefTitle.setText("");
            for (TextView line : briefLines) line.setText("");
            return;
        }
        briefTitle.setText(feed.briefTitle != null ? feed.briefTitle : "Daily Brief");
        for (int i = 0; i < briefLines.size(); i++) {
            briefLines.get(i).setText(i < feed.briefLines.size() ? feed.briefLines.get(i) : "");
        }
    }

    private void renderPlaying(boolean immediate) {
        String raw = feed == null ? null : feed.nowPlaying;
        boolean present = raw != null && !raw.trim().isEmpty()
                && !"Nothing playing".equalsIgnoreCase(raw.trim()) && !feedStale();
        long now = System.currentTimeMillis();
        if (present) {
            playingText = raw.trim();
            playingLastSeenAt = now;
        }
        boolean wasShown = playingShown;
        // 20 s idle grace before the voice slot hands back to the Muse
        // note. The brief broadside owns the whole face while it shows,
        // voice slot and rail included.
        boolean show = playingText != null && !briefShowing
                && (present || now - playingLastSeenAt < 20000L);
        playingShown = show;
        if (!show) {
            if (playingBlock.getVisibility() == VISIBLE && !immediate) fadeView(playingBlock, false, 1200);
            else {
                playingBlock.setVisibility(GONE);
                playingBlock.setAlpha(0f);
            }
            if (now - playingLastSeenAt >= 20000L) playingText = null;
            if (wasShown && !briefShowing) {
                // Playback ended: the Muse note returns to the voice
                // slot if one is live. The rail never left.
                refreshVoice(true);
            } else {
                refreshVoiceBar();
            }
            return;
        }
        if (!wasShown) {
            // Playback started: the note yields the voice slot.
            fadeView(noteBlock, false, 600);
            voiceBar.setVisibility(VISIBLE);
        }
        String track = playingText;
        String artist = "";
        int split = playingText.indexOf(" - ");
        if (split > 0 && split < playingText.length() - 3) {
            track = playingText.substring(0, split).trim();
            artist = playingText.substring(split + 3).trim();
        } else {
            int colon = playingText.indexOf(": ");
            if (colon > 0 && colon <= 24) {
                track = playingText.substring(colon + 2).trim();
            }
        }
        playingTrack.setText(track);
        playingArtist.setText(artist);
        playingArtist.setVisibility(artist.isEmpty() ? GONE : VISIBLE);
        playingBlock.setAlpha(1f);
        if (playingBlock.getVisibility() != VISIBLE) {
            playingBlock.setVisibility(VISIBLE);
            if (!immediate) fadeView(playingBlock, true, 900);
            else playingBlock.setAlpha(1f);
        }
    }

    private void refreshBriefRotation() {
        if (!active) return;
        long now = System.currentTimeMillis();
        Calendar cal = Calendar.getInstance();
        int hour = cal.get(Calendar.HOUR_OF_DAY);
        boolean eligible = !night && hour >= 7 && hour < 21 && feed != null && feed.hasBrief()
                && feed.briefLines != null && !feed.briefLines.isEmpty() && now >= briefYieldUntil;
        if (briefShowing) {
            if (!eligible || now - briefStartedAt >= 45000L) {
                setBriefShowing(false);
                nextBriefAt = now + 300000L - 45000L;
            }
            return;
        }
        if (eligible && showStartedAt > 0 && now >= nextBriefAt) {
            setBriefShowing(true);
            briefStartedAt = now;
        }
    }

    private void setBriefShowing(boolean show) {
        if (briefShowing == show) return;
        briefShowing = show;
        if (show) {
            fadeView(nextBlock, false, 800);
            fadeView(statusBlock, false, 800);
            fadeView(voiceBar, false, 800);
            fadeView(noteBlock, false, 800);
            fadeView(playingBlock, false, 800);
            fadeView(railDatum, false, 800);
            fadeView(railBlock, false, 800);
            fadeView(dashPageTv, false, 800);
            fadeView(calendarView, false, 800);
            handler.postDelayed(new Runnable() {
                public void run() {
                    if (!active || !briefShowing) return;
                    nextBlock.setVisibility(GONE);
                    statusBlock.setVisibility(GONE);
                    voiceBar.setVisibility(GONE);
                    noteBlock.setVisibility(GONE);
                    playingBlock.setVisibility(GONE);
                    railDatum.setVisibility(GONE);
                    railBlock.setVisibility(GONE);
                    dashPageTv.setVisibility(GONE);
                    calendarView.setVisibility(GONE);
                    briefBlock.setVisibility(VISIBLE);
                    fadeView(briefBlock, true, 1000);
                }
            }, 1050L);
        } else {
            fadeView(briefBlock, false, 900);
            handler.postDelayed(new Runnable() {
                public void run() {
                    if (!active || briefShowing) return;
                    briefBlock.setVisibility(GONE);
                    populateLedger();
                    populateNote();
                    populateDash();
                    renderPlaying(true);
                    calendarView.setVisibility(VISIBLE);
                    View[] views = new View[]{nextBlock, statusBlock, voiceBar, noteBlock,
                            playingBlock, railDatum, railBlock, dashPageTv, calendarView};
                    for (View v : views) {
                        if (v.getVisibility() == VISIBLE) fadeView(v, true, 900);
                    }
                }
            }, 1150L);
        }
    }

    private void fadeView(final View v, boolean in, int duration) {
        if (v == null) return;
        ObjectAnimator a = ObjectAnimator.ofFloat(v, "alpha", v.getAlpha(), in ? 1f : 0f);
        a.setDuration(duration);
        a.setInterpolator(new PathInterpolator(0.22f, 1f, 0.36f, 1f));
        if (!in) {
            a.addListener(new AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(Animator animation) {
                    if (v.getAlpha() == 0f) v.setVisibility(GONE);
                }
            });
        }
        a.start();
    }

    private void updateTimeAndEnvironment() {
        Date nowDate = new Date();
        String formatted = new SimpleDateFormat("h:mm a", Locale.US).format(nowDate);
        int split = formatted.lastIndexOf(' ');
        String digits = split >= 0 ? formatted.substring(0, split) : formatted;
        String meridiem = split >= 0 ? formatted.substring(split + 1).toUpperCase(Locale.US) : "";
        if (!digits.equals(lastClock)) {
            lastClock = digits;
            clockTv.setText(digits);
            meridiemTv.setText(meridiem);
            calendarView.invalidate();
            if (active && !firstRender) {
                ObjectAnimator a = ObjectAnimator.ofFloat(clockRow, "alpha", 0.35f, 1f);
                a.setDuration(600);
                a.start();
            }
        } else {
            meridiemTv.setText(meridiem);
        }

        updateNightState();
        clockRow.setVisibility(clockEnabled ? VISIBLE : GONE);
        // Date and weather keep their own full-size lines at night too:
        // essential information never condenses.
        String fullDate = new SimpleDateFormat("EEEE, MMMM d", Locale.US).format(nowDate);
        dateTv.setText(fullDate);
        weatherTv.setText(weatherEnabled && weather != null ? displayWeather(weather) : "");
        weatherTv.setVisibility(clockEnabled && weatherEnabled ? VISIBLE : GONE);
        dateTv.setVisibility(clockEnabled ? VISIBLE : GONE);
        updateDuskOverlay();
    }

    /** Dashboard weather uses title case for the condition; the art face
     *  keeps the WeatherClient sentence-case form it was designed with. */
    private static String displayWeather(String raw) {
        String w = raw.trim();
        int split = w.indexOf(" \u00B7 ");
        if (split < 0 || split + 3 >= w.length()) return w;
        String condition = w.substring(split + 3);
        StringBuilder out = new StringBuilder(w.substring(0, split + 3));
        boolean capitalize = true;
        for (int i = 0; i < condition.length(); i++) {
            char ch = condition.charAt(i);
            if (capitalize && Character.isLetter(ch)) {
                out.append(Character.toUpperCase(ch));
                capitalize = false;
            } else {
                out.append(ch);
                if (ch == ' ') capitalize = true;
            }
        }
        return out.toString();
    }

    private void updateDuskOverlay() {
        // At night the uniform dim owns the darkening; the dusk ramp
        // only warms the backdrop on the way there.
        if (night) {
            duskOverlay.setAlpha(0f);
            return;
        }
        Calendar cal = Calendar.getInstance();
        int minute = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE);
        int sunset = sunsetMinute(cal);
        float alpha = 0f;
        if (sunset >= 0) {
            if (minute >= sunset && minute < sunset + 30) alpha = 0.16f * (minute - sunset) / 30f;
            else if (minute >= sunset + 30) alpha = 0.16f;
        }
        duskOverlay.setAlpha(alpha);
    }

    /** NOAA solar approximation for Astoria, returned as local minute of day. */
    private int sunsetMinute(Calendar local) {
        int day = local.get(Calendar.DAY_OF_YEAR);
        if (sunsetMinuteCache != -2 && sunsetDayCache == day) return sunsetMinuteCache;
        double lat = 40.7644;
        double lng = -73.9235;
        double gamma = 2.0 * Math.PI / 365.0 * (day - 1 + 0.5);
        double eqtime = 229.18 * (0.000075 + 0.001868 * Math.cos(gamma) - 0.032077 * Math.sin(gamma)
                - 0.014615 * Math.cos(2 * gamma) - 0.040849 * Math.sin(2 * gamma));
        double decl = 0.006918 - 0.399912 * Math.cos(gamma) + 0.070257 * Math.sin(gamma)
                - 0.006758 * Math.cos(2 * gamma) + 0.000907 * Math.sin(2 * gamma)
                - 0.002697 * Math.cos(3 * gamma) + 0.00148 * Math.sin(3 * gamma);
        double latRad = Math.toRadians(lat);
        double cosHa = (Math.cos(Math.toRadians(90.833)) / (Math.cos(latRad) * Math.cos(decl))
                - Math.tan(latRad) * Math.tan(decl));
        cosHa = Math.max(-1.0, Math.min(1.0, cosHa));
        double ha = Math.toDegrees(Math.acos(cosHa));
        double utcMinutes = 720.0 - 4.0 * (lng + ha) - eqtime;
        int offsetMinutes = (int) Math.round(TimeZone.getDefault().getOffset(local.getTimeInMillis()) / 60000.0);
        int result = (int) Math.round(utcMinutes + offsetMinutes);
        sunsetMinuteCache = result;
        sunsetDayCache = day;
        return result;
    }

    /** Night detection is unchanged (house Night mode, or 23:00 to
     *  06:30 local). What night DOES changed in v0.5.0: instead of a
     *  parchment recolour, a hidden calendar, and suppressed rows,
     *  the single black veil fades in over the identical paper face
     *  and everything simply gets dimmer, calendar included. */
    private void updateNightState() {
        Calendar cal = Calendar.getInstance();
        int minute = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE);
        boolean modeNight = feed != null && feed.houseMode != null && "Night".equalsIgnoreCase(feed.houseMode.trim());
        boolean timeNight = minute >= 23 * 60 || minute < 6 * 60 + 30;
        boolean newNight = modeNight || timeNight;
        modeNightNow = modeNight;
        if (!nightInitialized) {
            night = newNight;
            nightInitialized = true;
            nightDim.setAlpha(night ? NIGHT_DIM_ALPHA : 0f);
            applyPalette();
            populateLedger();
            populateNote();
            populateDash();
            return;
        }
        if (newNight == night) return;
        night = newNight;
        final float target = night ? NIGHT_DIM_ALPHA : 0f;
        ObjectAnimator a = ObjectAnimator.ofFloat(nightDim, "alpha", nightDim.getAlpha(), target);
        a.setDuration(30000L);
        a.setInterpolator(new DecelerateInterpolator());
        a.start();
        applyPalette();
        populateLedger();
        populateNote();
        populateDash();
        if (night) setBriefShowing(false);
    }

    /** One palette now, day and night (Render B). The method stays
     *  because populate paths call it; it simply pins the paper
     *  colours unconditionally. */
    private void applyPalette() {
        clockTv.setTextColor(ink(0.96f));
        meridiemTv.setTextColor(col(MID, 1f));
        dateTv.setTextColor(ink(0.96f));
        weatherTv.setTextColor(col(SECONDARY, 1f));
        datumRule.setBackgroundColor(col(HAIRLINE, 1f));
        nextLabel.setTextColor(col(NEXT_INK, 1f));
        nextTitle.setTextColor(ink(0.96f));
        briefEyebrow.setTextColor(accent(0.90f));
        briefTitle.setTextColor(ink(0.96f));
        for (TextView line : briefLines) line.setTextColor(ink(0.88f));
        voiceBar.setBackgroundColor(accent(0.90f));
        noteBody.setTextColor(ink(0.92f));
        noteAttribution.setTextColor(accent(0.88f));
        playingEyebrow.setTextColor(accent(0.90f));
        playingTrack.setTextColor(ink(0.96f));
        playingArtist.setTextColor(ink(0.82f));
        railDatum.setBackgroundColor(col(HAIRLINE, 1f));
        dashTag.setTextColor(accent(1f));
        dashLine.setTextColor(col(INK_SOFT, 1f));
        dashPageTv.setTextColor(col(FAINT, 1f));
        calendarView.invalidate();
    }

    private boolean feedStale() {
        if (!liveFeed || feed == null || feed.updatedAt == null) return false;
        long updated = MuseFeed.parseIso(feed.updatedAt);
        return updated > 0 && System.currentTimeMillis() - updated > 45L * 60L * 1000L;
    }

    // Notifications. Feed alerts are single strings, so a category and
    // headline are split only when the producer encoded a short prefix
    // before a colon. No category or fact is invented otherwise.
    private void offerNewAlerts() {
        if (feed == null) return;
        HashSet<String> nowPresent = new HashSet<String>();
        if (feed.alerts != null) {
            for (String raw : feed.alerts) {
                if (raw == null) continue;
                String alert = raw.trim();
                if (alert.isEmpty()) continue;
                nowPresent.add(alert);
                if (!alertsPresent.contains(alert)) enqueueAlert(alert);
            }
        }
        alertsPresent.clear();
        alertsPresent.addAll(nowPresent);
    }

    private void enqueueAlert(String alert) {
        long now = System.currentTimeMillis();
        if (night && !isHighPriority(alert)) return;
        if (alert.equals(activeAlert)) {
            long extended = Math.min(activeAlertStartedAt + 24000L, activeAlertDeadline + 6000L);
            if (extended > activeAlertDeadline) {
                activeAlertDeadline = extended;
                scheduleActiveAlertFade();
            }
            return;
        }
        Long shown = alertShownAt.get(alert);
        if (shown != null && now - shown.longValue() < 30000L) return;
        for (QueuedAlert q : alertQueue) if (q.text.equals(alert)) return;
        if (alertQueue.size() >= 3) alertQueue.poll();
        alertQueue.add(new QueuedAlert(alert, now));
        if (isHighPriority(alert) && activeAlert != null && !isHighPriority(activeAlert) && !alertFading) {
            handler.removeCallbacks(alertFadeRunnable);
            handler.postDelayed(alertFadeRunnable, 1000L);
        } else {
            pumpAlerts();
        }
    }

    private final Runnable alertFadeRunnable = new Runnable() {
        public void run() { fadeOutActiveAlert(1500); }
    };

    private void scheduleActiveAlertFade() {
        handler.removeCallbacks(alertFadeRunnable);
        long delay = Math.max(0L, activeAlertDeadline - System.currentTimeMillis());
        handler.postDelayed(alertFadeRunnable, delay);
    }

    private void pumpAlerts() {
        if (!active || activeAlert != null || alertFading) return;
        QueuedAlert next = null;
        long now = System.currentTimeMillis();
        while (!alertQueue.isEmpty()) {
            QueuedAlert candidate = alertQueue.poll();
            if (now - candidate.queuedAt <= 60000L) {
                next = candidate;
                break;
            }
        }
        if (next == null) return;
        showAlert(next.text);
    }

    private void showAlert(String alert) {
        activeAlert = alert;
        activeAlertStartedAt = System.currentTimeMillis();
        String lower = alert.toLowerCase(Locale.US);
        long hold = lower.contains("doorbell") || lower.contains("front door") ? 18000L : 12000L;
        activeAlertDeadline = activeAlertStartedAt + 500L + hold;

        String category = null;
        String headline = alert;
        int colon = alert.indexOf(':');
        if (colon > 0 && colon <= 20 && colon + 1 < alert.length()) {
            category = alert.substring(0, colon).trim().toUpperCase(Locale.US);
            headline = alert.substring(colon + 1).trim();
        } else if (lower.contains("doorbell")) {
            category = "DOORBELL";
        }
        notificationCategory.setText(category == null ? "" : category);
        notificationCategory.setVisibility(category == null ? GONE : VISIBLE);
        notificationHeadline.setText(headline);
        notificationTime.setText("Just now");
        applyNotificationPalette();
        setNotificationWidth(category, headline);
        notificationBox.setVisibility(VISIBLE);
        notificationBox.post(new Runnable() {
            public void run() {
                FrameLayout.LayoutParams bp = (FrameLayout.LayoutParams) notificationBar.getLayoutParams();
                bp.height = notificationBox.getHeight();
                notificationBar.setLayoutParams(bp);
            }
        });
        ObjectAnimator a = ObjectAnimator.ofFloat(notificationBox, "alpha", 0f, 1f);
        a.setDuration(500);
        a.setInterpolator(new PathInterpolator(0.22f, 1f, 0.36f, 1f));
        a.start();
        scheduleActiveAlertFade();
    }

    private void applyNotificationPalette() {
        if (night) {
            notificationBox.setBackgroundColor(Color.argb(204, Color.red(NIGHT_VEIL), Color.green(NIGHT_VEIL), Color.blue(NIGHT_VEIL)));
            notificationBar.setBackgroundColor(Color.argb(230, Color.red(NIGHT_ACCENT), Color.green(NIGHT_ACCENT), Color.blue(NIGHT_ACCENT)));
            notificationCategory.setTextColor(Color.argb(235, Color.red(NIGHT_ACCENT), Color.green(NIGHT_ACCENT), Color.blue(NIGHT_ACCENT)));
            notificationHeadline.setTextColor(parchment(0.94f));
            notificationTime.setTextColor(parchment(0.62f));
        } else {
            notificationBox.setBackgroundColor(Color.argb(143, Color.red(PAPER), Color.green(PAPER), Color.blue(PAPER)));
            notificationBar.setBackgroundColor(accent(0.90f));
            notificationCategory.setTextColor(accent(0.92f));
            notificationHeadline.setTextColor(ink(0.94f));
            notificationTime.setTextColor(ink(0.72f));
        }
    }

    private void setNotificationWidth(String category, String headline) {
        Paint paint = new Paint();
        paint.setTypeface(sansMedium);
        paint.setTextSize(P(58));
        float width = paint.measureText(headline == null ? "" : headline);
        paint.setTypeface(sansSemiBold);
        paint.setTextSize(P(44));
        if (category != null) width = Math.max(width, paint.measureText(category) * 1.16f);
        paint.setTypeface(sansRegular);
        paint.setTextSize(P(46));
        width = Math.max(width, paint.measureText("Just now"));
        double widthPanel = width * 4.0 / density + 84.0;
        int clamped = (int) Math.max(680, Math.min(1120, Math.ceil(widthPanel)));
        LayoutParams lp = (LayoutParams) notificationBox.getLayoutParams();
        lp.width = P(clamped);
        notificationBox.setLayoutParams(lp);
    }

    private void fadeOutActiveAlert(int duration) {
        if (activeAlert == null || alertFading) return;
        alertFading = true;
        handler.removeCallbacks(alertFadeRunnable);
        ObjectAnimator a = ObjectAnimator.ofFloat(notificationBox, "alpha", notificationBox.getAlpha(), 0f);
        a.setDuration(duration);
        a.setInterpolator(new DecelerateInterpolator());
        a.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                notificationBox.setVisibility(GONE);
                if (activeAlert != null) alertShownAt.put(activeAlert, System.currentTimeMillis());
                activeAlert = null;
                alertFading = false;
                if (!alertQueue.isEmpty()) {
                    handler.postDelayed(new Runnable() {
                        public void run() { pumpAlerts(); }
                    }, 2000L);
                }
            }
        });
        a.start();
    }

    private void hideNotificationNow() {
        handler.removeCallbacks(alertFadeRunnable);
        notificationBox.setAlpha(0f);
        notificationBox.setVisibility(GONE);
        if (activeAlert != null) alertShownAt.put(activeAlert, System.currentTimeMillis());
        activeAlert = null;
        alertFading = false;
        alertQueue.clear();
    }

    private boolean isHighPriority(String alert) {
        String lower = alert.toLowerCase(Locale.US);
        return lower.contains("doorbell") || lower.contains("front door") || lower.contains("arrival");
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    private static String join(List<String> values) {
        if (values == null) return "";
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) out.append(", ");
            out.append(values.get(i));
        }
        return out.toString();
    }

    /** One presence line for the status block: a coloured dot plus
     *  text, or (note lines) text only, indented to the text rail. */
    private static class StatusLine {
        final int dotColor;
        final String text;
        final boolean note;
        StatusLine(int dotColor, String text, boolean note) {
            this.dotColor = dotColor;
            this.text = text;
            this.note = note;
        }
    }

    private static class Dot extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        Dot(Context c, int colorRgb) {
            super(c);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(col(colorRgb, 1f));
            setWillNotDraw(false);
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float r = Math.min(getWidth(), getHeight()) / 2f;
            canvas.drawCircle(getWidth() / 2f, getHeight() / 2f, r, paint);
        }
    }

    /**
     * The wall calendar, drawn on canvas inside its pinned block
     * (panel x1360 y144, 2304x1700; all math here is in block-relative
     * panel px, converted with P()). Render B treatment: an editorial
     * wall calendar on open plaster. Month in Newsreader Regular 128,
     * weekday headers Source Sans SemiBold 48 tracked in #6B6046 over
     * a #C9BB9C rule, one #DDD0B2 hairline under each week row, no
     * vertical gridlines. Numerals Newsreader 72 in faint tan #8A7C5C
     * (past days and non-month padding lighter, #B3A582, and padding
     * days DO render their numerals). Today is a FILLED #24424D tile,
     * radius 28, its numeral Source Sans SemiBold in paper #F4ECDB.
     * Every current-month day with events carries the first event's
     * title word-wrapped to two lines (never cut mid-word) with a
     * "+N more" tally under it; today with no events reads "Today".
     * ALL weeks of the month render. The month always comes from the
     * device clock; feed events overlay only when the feed's calendar
     * month matches it, so a stale or absent calendar field degrades
     * to a plain grid. One palette day and night: at night the parent
     * dims the whole face uniformly instead.
     */
    private class CalendarGrid extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF tileRect = new RectF();
        private final String[] weekdayLabels = {"SUN", "MON", "TUE", "WED", "THU", "FRI", "SAT"};

        CalendarGrid(Context c) {
            super(c);
            setWillNotDraw(false);
        }

        private int eventTotal(int dom, String monthKey) {
            if (feed == null || !feed.hasCalendar() || !monthKey.equals(feed.calendarMonth)) return 0;
            Integer total = feed.calendarTotals.get(dom);
            return total == null ? 0 : total.intValue();
        }

        private String firstEventTitle(int dom, String monthKey) {
            if (feed == null || !feed.hasCalendar() || !monthKey.equals(feed.calendarMonth)) return null;
            List<MuseFeed.CalEvent> events = feed.calendarEvents.get(dom);
            if (events == null) return null;
            for (MuseFeed.CalEvent e : events) {
                if (e.title != null && !e.title.trim().isEmpty()) return e.title.trim();
            }
            return null;
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            Calendar now = Calendar.getInstance();
            int year = now.get(Calendar.YEAR);
            int month = now.get(Calendar.MONTH);
            int today = now.get(Calendar.DAY_OF_MONTH);
            String monthKey = new SimpleDateFormat("yyyy-MM", Locale.US).format(now.getTime());

            Calendar first = Calendar.getInstance();
            first.set(year, month, 1);
            int daysInMonth = first.getActualMaximum(Calendar.DAY_OF_MONTH);
            int startOffset = first.get(Calendar.DAY_OF_WEEK) - 1; // Sunday first
            Calendar prev = (Calendar) first.clone();
            prev.add(Calendar.MONTH, -1);
            int prevDays = prev.getActualMaximum(Calendar.DAY_OF_MONTH);
            int weeks = (int) Math.ceil((startOffset + daysInMonth) / 7.0);
            float colW = 2304f / 7f;
            int gridTop = 282;
            int rowH = 236;

            // Month title, Newsreader Regular 128, flush left.
            paint.setStyle(Paint.Style.FILL);
            paint.setTypeface(newsRegular36);
            paint.setTextSize(P(128));
            paint.setLetterSpacing(-0.01f);
            paint.setFakeBoldText(false);
            paint.setTextAlign(Paint.Align.LEFT);
            paint.setColor(ink(0.96f));
            String monthName = new SimpleDateFormat("MMMM", Locale.US).format(now.getTime());
            canvas.drawText(monthName, P(24), P(118), paint);

            // Weekday headers, Source Sans SemiBold 48 tracked 0.125
            // in #6B6046, left-aligned on the same rail.
            paint.setTypeface(sansSemiBold);
            paint.setTextSize(P(48));
            paint.setLetterSpacing(0.125f);
            paint.setColor(col(HEADER, 1f));
            for (int i = 0; i < 7; i++) {
                canvas.drawText(weekdayLabels[i], P(i * colW + 24), P(238), paint);
            }
            paint.setLetterSpacing(0f);

            // Header rule (#C9BB9C, 4 panel), then a #DDD0B2 hairline
            // under every week row.
            paint.setColor(col(HAIRLINE, 1f));
            canvas.drawRect(0f, P(262), P(2304), P(266), paint);
            paint.setColor(col(HAIRLINE_SOFT, 1f));
            for (int r = 1; r <= weeks; r++) {
                int y = gridTop + r * rowH;
                canvas.drawRect(0f, P(y), P(2304), P(y + 2), paint);
            }

            for (int cell = 0; cell < weeks * 7; cell++) {
                int dom = cell - startOffset + 1;
                boolean inMonth = dom >= 1 && dom <= daysInMonth;
                int shown = inMonth ? dom : (dom < 1 ? prevDays + dom : dom - daysInMonth);
                int colIdx = cell % 7;
                int row = cell / 7;
                float cellX = colIdx * colW;
                int rowTop = gridTop + row * rowH;
                boolean isToday = inMonth && dom == today;
                boolean isPast = inMonth && dom < today;

                if (isToday) {
                    // The filled tile: the one filled surface on the
                    // face, a matte mineral plaque.
                    tileRect.set(P(cellX + 2), P(rowTop + 4), P(cellX + colW - 2), P(rowTop + rowH - 4));
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor(accent(1f));
                    canvas.drawRoundRect(tileRect, P(28), P(28), paint);
                }

                // Numeral: Newsreader 72 in faint tan; past days and
                // padding days lighter; today SemiBold paper on tile.
                if (isToday) {
                    paint.setTypeface(sansSemiBold);
                    paint.setColor(tilePaper(1f));
                } else {
                    paint.setTypeface(newsRegular36);
                    paint.setColor(col(inMonth && !isPast ? FAINT : DIM_NUM, 1f));
                }
                paint.setTextSize(P(72));
                paint.setTextAlign(Paint.Align.LEFT);
                paint.setFakeBoldText(false);
                canvas.drawText(String.valueOf(shown), P(cellX + 24), P(rowTop + 84), paint);

                if (!inMonth) continue;
                int total = eventTotal(dom, monthKey);
                String title = total > 0 ? firstEventTitle(dom, monthKey) : null;
                String[] labelLines = null;
                if (title != null) {
                    paint.setTypeface(sansMedium);
                    paint.setTextSize(P(48));
                    String wrapped = wrapWords(title, paint, P(colW - 48), 2);
                    labelLines = wrapped.split("\n");
                } else if (isToday) {
                    labelLines = new String[]{"Today"};
                }
                if (labelLines == null) continue;
                paint.setTypeface(sansMedium);
                paint.setTextSize(P(48));
                paint.setColor(isToday ? tilePaper(1f) : col(INK_SOFT, 1f));
                for (int li = 0; li < labelLines.length; li++) {
                    canvas.drawText(labelLines[li], P(cellX + 24), P(rowTop + 134 + li * 56), paint);
                }
                if (total > 1) {
                    paint.setTypeface(sansRegular);
                    paint.setTextSize(P(42));
                    paint.setColor(isToday ? tilePaper(0.75f) : col(FAINT, 1f));
                    int moreBaseline = rowTop + 134 + (labelLines.length - 1) * 56 + 38;
                    canvas.drawText("+" + (total - 1) + " more", P(cellX + 24), P(moreBaseline), paint);
                }
            }
        }
    }
}
