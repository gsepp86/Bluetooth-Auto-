package it.radiosmart.bluetoothauto;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.media.AudioManager;
import android.os.Build;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Interfaccia dell'app disegnata interamente su Canvas.
 * Spazio di progetto 1024x600 (display dell'autoradio), scalato per adattarsi.
 */
public class AutoView extends View implements Player.Listener, BtLink.Listener {

    private static final float DW = 1024f;
    private static final float DH = 600f;

    private static final int PAGE_MUSIC = 0;
    private static final int PAGE_PHONE = 1;
    private static final int PAGE_BT = 2;
    private static final int PAGE_AUDIO = 3;

    private static final int DRAG_NONE = 0;
    private static final int DRAG_PLAYLIST = 1;
    private static final int DRAG_CALLS = 2;
    private static final int DRAG_DEVICES = 3;
    private static final int DRAG_SEEK = 4;
    private static final int DRAG_VOLUME = 5;
    private static final int DRAG_SYSVOLUME = 6;

    private static final String PREFS = "bt_prefs";
    private static final int SPEC_N = 34;

    private Context ctx;
    private SharedPreferences prefs;
    private AudioManager am;
    private Player player;
    private BtLink bt;

    private float scale = 1f;
    private float offX = 0f;
    private float offY = 0f;

    // ---- stato ----
    private int page = PAGE_MUSIC;
    private int themeIndex = 0;
    private int volume = 60;
    private boolean spectrumOn = true;
    private boolean themePanel;
    private boolean callsBt = true;
    private int listMode = 0;
    private String dial = "";
    private String libraryHint = "";
    private String toastText = "";
    private long toastUntil = 0L;
    private String clockText = "--:--";
    private long clockStamp = 0L;

    private List<Music.Track> tracks = new ArrayList<Music.Track>();
    private final List<Calls.Entry> recentCalls = new ArrayList<Calls.Entry>();
    private final List<Calls.Entry> contacts = new ArrayList<Calls.Entry>();
    private boolean callsLoaded;
    private final List<AudioIo.Out> outputs = new ArrayList<AudioIo.Out>();
    private long outputsStamp;
    private boolean hasSco;

    private int plOffset;
    private int listOffset;
    private int devOffset;

    // ---- tocchi ----
    private int dragKind = DRAG_NONE;
    private float dragLast;
    private float dragAccum;
    private float dragged;
    private long downTime;
    private boolean seeking;
    private int seekPreview;

    // ---- animazione ----
    private double seekAnim;
    private float curProgress;
    private final float[] specA = new float[SPEC_N];
    private final float[] specB = new float[SPEC_N];
    private long lastFrameMs;

    private final SimpleDateFormat clockFmt = new SimpleDateFormat("HH:mm", Locale.getDefault());

    // ---- geometria ----
    private final RectF rRail = new RectF(10f, 88f, 96f, 508f);
    private final RectF[] rTab = new RectF[4];
    private final RectF rMini = new RectF(10f, 514f, 1014f, 592f);
    private final RectF rMiniArt = new RectF(24f, 526f, 80f, 582f);
    private final RectF rMiniPrev = new RectF(416f, 529f, 452f, 565f);
    private final RectF rMiniPlay = new RectF(470f, 517f, 530f, 577f);
    private final RectF rMiniNext = new RectF(540f, 529f, 576f, 565f);
    private final RectF rMiniSeek = new RectF(598f, 545f, 820f, 561f);
    private final RectF rVol = new RectF(874f, 543f, 1000f, 563f);

    private final RectF rHeaderHome = new RectF(14f, 21f, 50f, 57f);
    private final RectF rHeaderPill = new RectF(300f, 20f, 640f, 58f);
    private final RectF rHeaderBack = new RectF(740f, 21f, 776f, 57f);
    private final RectF rHeaderGear = new RectF(792f, 21f, 828f, 57f);
    private final RectF rHeaderTheme = new RectF(844f, 21f, 880f, 57f);
    private final RectF rThemePanel = new RectF(250f, 110f, 774f, 496f);
    private final RectF[] rThemeChip = new RectF[Theme.ALL.length];
    private final RectF rThemeClose = new RectF(462f, 452f, 562f, 484f);

    private final RectF rMusicCard = new RectF(128f, 96f, 700f, 500f);
    private final RectF rArt = new RectF(148f, 128f, 368f, 348f);
    private final RectF rSeek = new RectF(388f, 264f, 680f, 300f);
    private final RectF[] rMusicBtn = new RectF[5];
    private final RectF rSpec = new RectF(148f, 396f, 680f, 484f);
    private final RectF rPlayCard = new RectF(716f, 96f, 1004f, 500f);
    private final RectF[] rPlRow = new RectF[9];
    private final RectF rPlRefresh = new RectF(866f, 104f, 992f, 132f);

    private final RectF rDialCard = new RectF(128f, 96f, 470f, 504f);
    private final RectF rDialText = new RectF(146f, 132f, 452f, 186f);
    private final RectF rBackspace = new RectF(406f, 140f, 442f, 178f);
    private final RectF[] rKey = new RectF[12];
    private final RectF rCallBtn = new RectF(152f, 448f, 448f, 492);
    private final RectF rPhoneCard = new RectF(490f, 96f, 1004f, 504);
    private final RectF[] rListRow = new RectF[9];
    private final RectF rTabRecent = new RectF(506f, 108f, 604f, 142f);
    private final RectF rTabContacts = new RectF(612f, 108f, 710f, 142f);
    private final RectF rListRefresh = new RectF(884f, 108f, 988f, 142f);

    private final RectF rDevCard = new RectF(128f, 96f, 660f, 504f);
    private final RectF[] rDevRow = new RectF[6];
    private final RectF rConnCard = new RectF(680f, 96f, 1004f, 300f);
    private final RectF rBtCard = new RectF(680f, 314f, 1004f, 504f);
    private final RectF[] rBtBtn = new RectF[3];

    private final RectF rAudioCard = new RectF(128f, 96f, 680f, 504f);
    private final RectF[] rAudioRow = new RectF[8];
    private final RectF rInfoCard = new RectF(700f, 96f, 1004f, 504f);
    private final RectF[] rInfoBtn = new RectF[2];

    // ---- paint ----
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Typeface tfBold = Typeface.create("sans-serif", Typeface.BOLD);
    private final Typeface tfMed = Typeface.create("sans-serif", Typeface.NORMAL);
    private final Typeface tfCond = Typeface.create("sans-serif-condensed", Typeface.BOLD);
    private Shader bgShader;
    private Shader glowShader;
    private Shader planetShader;

    public AutoView(Context c) {
        super(c);
        init(c);
    }

    private void init(Context c) {
        ctx = c;
        prefs = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        player = Player.get(c);
        bt = new BtLink(c);
        setFocusable(true);
        setKeepScreenOn(true);

        player.addListener(this);
        bt.addListener(this);

        for (int i = 0; i < rTab.length; i++) {
            float y = 100f + i * 100f;
            rTab[i] = new RectF(18f, y, 88f, y + 92f);
        }
        for (int i = 0; i < rPlRow.length; i++) {
            float y = 140f + i * 38f;
            rPlRow[i] = new RectF(728f, y, 992f, y + 34f);
        }
        rMusicBtn[0] = new RectF(384f, 328f, 416f, 360f);
        rMusicBtn[1] = new RectF(430f, 316f, 470f, 356f);
        rMusicBtn[2] = new RectF(472f, 302f, 532f, 362f);
        rMusicBtn[3] = new RectF(534f, 316f, 574f, 356f);
        rMusicBtn[4] = new RectF(588f, 328f, 620f, 360f);

        float[] kx = {152f, 254f, 356f};
        float[] ky = {196f, 258f, 320f, 382f};
        for (int i = 0; i < 12; i++) {
            float x = kx[i % 3];
            float y = ky[i / 3];
            rKey[i] = new RectF(x, y, x + 92f, y + 54f);
        }
        for (int i = 0; i < rListRow.length; i++) {
            float y = 152f + i * 38f;
            rListRow[i] = new RectF(506f, y, 988f, y + 34f);
        }
        for (int i = 0; i < rDevRow.length; i++) {
            float y = 142f + i * 58f;
            rDevRow[i] = new RectF(144f, y, 644f, y + 54f);
        }
        rBtBtn[0] = new RectF(696f, 330f, 988f, 374f);
        rBtBtn[1] = new RectF(696f, 386f, 988f, 430f);
        rBtBtn[2] = new RectF(696f, 442f, 988f, 486f);
        for (int i = 0; i < rAudioRow.length; i++) {
            float y = 140f + i * 44f;
            rAudioRow[i] = new RectF(144f, y, 664f, y + 40f);
        }
        rInfoBtn[0] = new RectF(716f, 380f, 988f, 424f);
        rInfoBtn[1] = new RectF(716f, 436f, 988f, 480f);
        for (int i = 0; i < rThemeChip.length; i++) {
            float x = 268f + (i % 2) * 256f;
            float y = 180f + (i / 2) * 54f;
            rThemeChip[i] = new RectF(x, y, x + 232f, y + 46f);
        }

        loadPrefs();
        buildPaints();

        try {
            if (am != null) {
                int max = Math.max(1, am.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
                volume = Math.round(am.getStreamVolume(AudioManager.STREAM_MUSIC) * 100f / max);
            }
        } catch (Exception ignored) {
        }

        curProgress = 0f;
        seekAnim = 0;
        lastFrameMs = SystemClock.uptimeMillis();
        notice("Pronto");
    }

    private void loadPrefs() {
        themeIndex = Math.abs(prefs.getInt("theme", 0)) % Theme.ALL.length;
        spectrumOn = prefs.getBoolean("spectrum", true);
        callsBt = prefs.getBoolean("calls_bt", true);
        player.setShuffle(prefs.getBoolean("shuffle", false));
        player.setRepeatAll(prefs.getBoolean("repeat", true));
        player.setPauseForOthers(prefs.getBoolean("pause_others", true));
        player.setDuckInsteadOfPause(prefs.getBoolean("duck", false));
        player.setResumeAfterFocus(prefs.getBoolean("resume", true));
    }

    private void savePrefs() {
        SharedPreferences.Editor e = prefs.edit();
        e.putInt("theme", themeIndex);
        e.putBoolean("spectrum", spectrumOn);
        e.putBoolean("calls_bt", callsBt);
        e.putBoolean("shuffle", player.shuffle());
        e.putBoolean("repeat", player.repeatAll());
        e.putBoolean("pause_others", player.pauseForOthers());
        e.putBoolean("duck", player.duckInsteadOfPause());
        e.putBoolean("resume", player.resumeAfterFocus());
        e.apply();
    }

    private void buildPaints() {
        Theme th = Theme.ALL[themeIndex];
        bgShader = new LinearGradient(0f, 0f, 0f, DH, th.bgTop, th.bgBottom, Shader.TileMode.CLAMP);
        glowShader = new RadialGradient(820f, 260f, 700f,
                new int[]{withAlpha(th.accent, 56), withAlpha(th.accent2, 22), 0x00000000},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP);
        planetShader = new RadialGradient(150f, 470f, 420f,
                new int[]{withAlpha(th.accent2, 46), withAlpha(th.accent, 12), 0x00000000},
                new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP);
    }

    // ------------------------------------------------------------------
    // Ciclo di vita
    // ------------------------------------------------------------------

    public void onShown() {
        bt.maybeRefresh(1200);
        outputsStamp = 0;
        refreshOutputs();
        if (tracks.isEmpty()) {
            refreshLibrary();
        }
        if (!callsLoaded) {
            loadCalls();
        }
        invalidate();
    }

    public void release() {
        try {
            player.removeListener(this);
        } catch (Exception ignored) {
        }
        try {
            bt.removeListener(this);
            bt.close();
        } catch (Exception ignored) {
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        player.addListener(this);
        bt.addListener(this);
        player.setQueue(tracks);
        onShown();
    }

    @Override
    protected void onDetachedFromWindow() {
        player.removeListener(this);
        bt.removeListener(this);
        super.onDetachedFromWindow();
    }

    @Override
    public void onPlayerChanged() {
        if (player.error().length() > 0) {
            notice(player.error());
            player.clearError();
        }
        postInvalidate();
    }

    @Override
    public void onBtChanged() {
        postInvalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        scale = Math.min(w / DW, h / DH);
        offX = (w - DW * scale) / 2f;
        offY = (h - DH * scale) / 2f;
    }

    // ------------------------------------------------------------------
    // Dati
    // ------------------------------------------------------------------

    private boolean canReadAudio() {
        String p = Build.VERSION.SDK_INT >= 33 ? Manifest.permission.READ_MEDIA_AUDIO
                : Manifest.permission.READ_EXTERNAL_STORAGE;
        return ctx.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED;
    }

    private boolean canReadContacts() {
        return ctx.checkSelfPermission(Manifest.permission.READ_CONTACTS)
                == PackageManager.PERMISSION_GRANTED;
    }

    private boolean canReadCallLog() {
        return ctx.checkSelfPermission(Manifest.permission.READ_CALL_LOG)
                == PackageManager.PERMISSION_GRANTED;
    }

    public void refreshLibrary() {
        if (!canReadAudio()) {
            libraryHint = "Consenti l'accesso ai file audio";
            invalidate();
            return;
        }
        libraryHint = "Aggiornamento...";
        invalidate();
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<Music.Track> list = Music.load(ctx);
                post(new Runnable() {
                    @Override
                    public void run() {
                        tracks = list;
                        player.setQueue(tracks);
                        libraryHint = list.isEmpty() ? "Nessun brano trovato" : "";
                        if (list.isEmpty()) {
                            notice("Nessun brano: controlla i file audio");
                        } else {
                            notice(list.size() + " brani nella libreria");
                        }
                        invalidate();
                    }
                });
            }
        }).start();
    }

    private void loadCalls() {
        callsLoaded = true;
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<Calls.Entry> rc = canReadCallLog()
                        ? Calls.recent(ctx, 80) : new ArrayList<Calls.Entry>();
                final List<Calls.Entry> ct = canReadContacts()
                        ? Calls.contacts(ctx, 400) : new ArrayList<Calls.Entry>();
                post(new Runnable() {
                    @Override
                    public void run() {
                        recentCalls.clear();
                        recentCalls.addAll(rc);
                        contacts.clear();
                        contacts.addAll(ct);
                        invalidate();
                    }
                });
            }
        }).start();
    }

    private void refreshOutputs() {
        if (SystemClock.uptimeMillis() - outputsStamp < 1500) {
            return;
        }
        outputsStamp = SystemClock.uptimeMillis();
        outputs.clear();
        outputs.addAll(AudioIo.outputs(ctx));
        hasSco = AudioIo.scoOutput(ctx) != null;
    }

    private AudioIo.Out btOutput() {
        for (AudioIo.Out o : outputs) {
            if (o.bluetooth) {
                return o;
            }
        }
        return null;
    }

    private AudioIo.Out speakerOutput() {
        for (AudioIo.Out o : outputs) {
            if (o.icon == AudioIo.ICON_SPEAKER) {
                return o;
            }
        }
        return null;
    }

    private String audioOutLabel() {
        if (player.sink() != null) {
            return labelOfSink();
        }
        AudioIo.Out bt = btOutput();
        if (bt != null) {
            return bt.name;
        }
        AudioIo.Out spk = speakerOutput();
        return spk != null ? spk.name : "Automatica";
    }

    private List<Calls.Entry> list() {
        return listMode == 0 ? recentCalls : contacts;
    }

    private int listSize() {
        return list().size();
    }

    // ------------------------------------------------------------------
    // Animazione e disegno
    // ------------------------------------------------------------------

    private void updateAnim(long now) {
        float dt = Math.min(0.06f, (now - lastFrameMs) / 1000f);
        lastFrameMs = now;
        float t = now / 1000f;

        int dur = player.duration();
        int pos = player.position();
        if (seeking) {
            pos = seekPreview;
        }
        float target = dur > 0 ? Math.max(0f, Math.min(1f, pos / (float) dur)) : 0f;
        if (seeking) {
            curProgress = target;
        } else {
            curProgress += (target - curProgress) * Math.min(1f, dt * 8f);
        }

        float power = player.isPlaying() ? 1f : 0.22f;
        for (int i = 0; i < SPEC_N; i++) {
            float w1 = Math.abs((float) (Math.sin(t * 2.3f + i * 0.61f) * Math.cos(t * 1.31f + i * 0.27f)));
            float w2 = Math.abs((float) (Math.sin(t * 1.7f + i * 0.49f) * Math.cos(t * 1.91f + i * 0.35f)));
            float v1 = spectrumOn ? power * (0.2f + 0.8f * w1) : 0.06f;
            float v2 = spectrumOn ? power * (0.2f + 0.8f * w2) : 0.06f;
            specA[i] += (v1 - specA[i]) * Math.min(1f, dt * 9f);
            specB[i] += (v2 - specB[i]) * Math.min(1f, dt * 9f);
        }
        if (now - clockStamp > 5000L) {
            clockText = clockFmt.format(new Date());
            clockStamp = now;
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        long now = SystemClock.uptimeMillis();
        updateAnim(now);
        Theme th = Theme.ALL[themeIndex];
        float t = now / 1000f;

        c.save();
        c.translate(offX, offY);
        c.scale(scale, scale);
        c.clipRect(0f, 0f, DW, DH);

        fill.setStyle(Paint.Style.FILL);
        fill.setShader(bgShader);
        c.drawRect(0f, 0f, DW, DH, fill);
        fill.setShader(glowShader);
        c.drawRect(0f, 0f, DW, DH, fill);
        fill.setShader(planetShader);
        c.drawOval(new RectF(-460f, 260f, 760f, 1100f), fill);
        fill.setShader(null);

        refreshOutputs();

        drawHeader(c, th);
        drawRail(c, th);
        if (page == PAGE_MUSIC) {
            drawMusic(c, th, t);
        } else if (page == PAGE_PHONE) {
            drawPhone(c, th);
        } else if (page == PAGE_BT) {
            drawBt(c, th, t);
        } else {
            drawAudio(c, th, t);
        }
        drawMini(c, th, t);

        if (now < toastUntil) {
            drawToast(c, th);
        }
        if (themePanel) {
            drawThemePanel(c, th);
        }
        c.restore();

        if (isShown()) {
            postInvalidateOnAnimation();
        }
    }

    // ------------------------------------------------------------------
    // Testo
    // ------------------------------------------------------------------

    private void txt(Canvas c, String s, float x, float y, float size, int color,
                     boolean bold, Paint.Align align) {
        textP.setTypeface(bold ? tfBold : tfMed);
        textP.setTextSize(size);
        textP.setColor(color);
        textP.setTextAlign(align);
        c.drawText(s, x, y, textP);
    }

    private void txtFitted(Canvas c, String s, float x, float y, float size, float maxW,
                           int color, boolean bold, Paint.Align align) {
        textP.setTypeface(bold ? tfBold : tfMed);
        textP.setTextSize(size);
        float w = textP.measureText(s);
        if (w > maxW && w > 0f) {
            textP.setTextSize(size * maxW / w);
        }
        textP.setColor(color);
        textP.setTextAlign(align);
        c.drawText(s, x, y, textP);
    }

    private void label(Canvas c, String s, float x, float y, Theme th) {
        txt(c, s, x, y, 12f, th.textDim, true, Paint.Align.LEFT);
    }

    private void wrap(Canvas c, String s, float x, float y, float size, float maxW,
                      int color, float lineH) {
        textP.setTypeface(tfMed);
        textP.setTextSize(size);
        textP.setColor(color);
        textP.setTextAlign(Paint.Align.LEFT);
        String[] words = s.split(" ");
        String line = "";
        float yy = y;
        for (int i = 0; i < words.length; i++) {
            String test = line.length() == 0 ? words[i] : line + " " + words[i];
            if (textP.measureText(test) > maxW && line.length() > 0) {
                c.drawText(line, x, yy, textP);
                yy += lineH;
                line = words[i];
            } else {
                line = test;
            }
        }
        if (line.length() > 0) {
            c.drawText(line, x, yy, textP);
        }
    }

    // ------------------------------------------------------------------
    // Parti comuni
    // ------------------------------------------------------------------

    private static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | ((alpha & 0xFF) << 24);
    }

    private void panel(Canvas c, RectF r, Theme th, float radius) {
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(th.panelFill);
        c.drawRoundRect(r, radius, radius, fill);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(1.2f);
        stroke.setColor(withAlpha(th.panelStroke, 180));
        c.drawRoundRect(r, radius, radius, stroke);
    }

    private void chip(Canvas c, RectF r, Theme th, String s, boolean on) {
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(on ? withAlpha(th.accent, 60) : withAlpha(0xFFFFFF, 12));
        c.drawRoundRect(r, r.height() / 2f, r.height() / 2f, fill);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(1.1f);
        stroke.setColor(on ? withAlpha(th.accent, 200) : withAlpha(th.panelStroke, 160));
        c.drawRoundRect(r, r.height() / 2f, r.height() / 2f, stroke);
        txtFitted(c, s, r.centerX(), r.centerY() + 5f, 13f, r.width() - 10f,
                on ? th.accent : th.textDim, true, Paint.Align.CENTER);
    }

    private void chipState(Canvas c, RectF r, Theme th, String s, int state) {
        boolean on = state == 2;
        boolean unknown = state < 0;
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(on ? withAlpha(th.accent, 60)
                : (unknown ? withAlpha(0xFFFFFF, 6) : withAlpha(0xFFFFFF, 12)));
        c.drawRoundRect(r, r.height() / 2f, r.height() / 2f, fill);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(1.1f);
        stroke.setColor(on ? withAlpha(th.accent, 200)
                : (unknown ? withAlpha(th.panelStroke, 90) : withAlpha(th.panelStroke, 160)));
        c.drawRoundRect(r, r.height() / 2f, r.height() / 2f, stroke);
        txtFitted(c, s, r.centerX(), r.centerY() + 5f, 13f, r.width() - 10f,
                on ? th.accent : withAlpha(th.textDim, unknown ? 130 : 220), true,
                Paint.Align.CENTER);
    }

    private void button(Canvas c, RectF r, Theme th, String s, boolean filled) {
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(filled ? withAlpha(th.accent, 70) : withAlpha(0xFFFFFF, 12));
        c.drawRoundRect(r, 12f, 12f, fill);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(1.3f);
        stroke.setColor(withAlpha(th.accent, filled ? 230 : 150));
        c.drawRoundRect(r, 12f, 12f, stroke);
        txtFitted(c, s, r.centerX(), r.centerY() + 6f, 15f, r.width() - 20f,
                filled ? th.text : th.textDim, true, Paint.Align.CENTER);
    }

    private void drawHeader(Canvas c, Theme th) {
        fill.setStyle(Paint.Style.FILL);
        fill.setShader(new LinearGradient(0f, 0f, 0f, 78f,
                withAlpha(th.accent, 40), withAlpha(th.accent, 0), Shader.TileMode.CLAMP));
        c.drawRect(0f, 0f, DW, 78f, fill);
        fill.setShader(null);

        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(1.2f);
        stroke.setColor(withAlpha(th.accent, 55));
        c.drawLine(108f, 78f, DW, 78f, stroke);

        drawHeaderButton(c, rHeaderHome, th, 0);
        drawBtIcon(c, 74f, 39f, 10f, th.accent);
        txtFitted(c, "Bluetooth Auto", 94f, 49f, 24f, 198f, th.text, true, Paint.Align.LEFT);

        BtLink.Dev dev = bt.connected();
        String name;
        int dot;
        if (!bt.available()) {
            name = "Bluetooth assente";
            dot = withAlpha(th.textDim, 150);
        } else if (!bt.enabled()) {
            name = "Bluetooth spento";
            dot = withAlpha(th.textDim, 150);
        } else if (dev != null) {
            name = dev.name;
            dot = 0xFF37E58A;
        } else if (bt.pairedCount() > 0) {
            name = bt.pairedCount() + " associati";
            dot = 0xFFFFB347;
        } else {
            name = "Nessun dispositivo";
            dot = withAlpha(th.textDim, 150);
        }
        textP.setTypeface(tfBold);
        textP.setTextSize(16f);
        float w = Math.min(340f, textP.measureText(name) + 52f);
        RectF pill = new RectF(300f, 20f, 300f + w, 58f);
        fill.setColor(withAlpha(dev != null ? th.accent : th.panelFill, 34));
        c.drawRoundRect(pill, 19f, 19f, fill);
        stroke.setStrokeWidth(1.1f);
        stroke.setColor(withAlpha(dev != null ? th.accent : th.panelStroke, 180));
        c.drawRoundRect(pill, 19f, 19f, stroke);
        fill.setColor(dot);
        c.drawCircle(pill.left + 20f, 39f, 6f, fill);
        txtFitted(c, name, pill.left + 34f, 45f, 16f, pill.width() - 46f,
                th.text, true, Paint.Align.LEFT);

        drawHeaderButton(c, rHeaderBack, th, 1);
        drawGear(c, rHeaderGear.centerX(), rHeaderGear.centerY(), 14f, th.text);
        drawPalette(c, rHeaderTheme.centerX(), rHeaderTheme.centerY(), 14f, th);
        txt(c, clockText, 1006f, 46f, 22f, th.text, true, Paint.Align.RIGHT);
    }

    private void drawHeaderButton(Canvas c, RectF r, Theme th, int kind) {
        float rad = Math.min(r.width(), r.height()) / 2f;
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(withAlpha(0xFFFFFF, 10));
        c.drawCircle(r.centerX(), r.centerY(), rad, fill);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(1.2f);
        stroke.setColor(withAlpha(th.accent, 150));
        c.drawCircle(r.centerX(), r.centerY(), rad - 1f, stroke);
        if (kind == 0) {
            drawHome(c, r.centerX(), r.centerY() - 1f, rad * 0.5f, th.text);
        } else {
            drawBackArrow(c, r.centerX() + 1f, r.centerY(), rad * 0.48f, th.text);
        }
    }

    private void drawHome(Canvas c, float cx, float cy, float s, int color) {
        Path p = new Path();
        p.moveTo(cx, cy - s);
        p.lineTo(cx + s, cy - s * 0.02f);
        p.lineTo(cx - s, cy - s * 0.02f);
        p.close();
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(color);
        c.drawPath(p, fill);
        c.drawRect(cx - s * 0.68f, cy - s * 0.04f, cx + s * 0.68f, cy + s * 0.9f, fill);
    }

    private void drawBackArrow(Canvas c, float cx, float cy, float s, int color) {
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(2.6f);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setColor(color);
        Path p = new Path();
        p.moveTo(cx + s * 0.6f, cy - s * 0.75f);
        p.lineTo(cx - s * 0.35f, cy);
        p.lineTo(cx + s * 0.6f, cy + s * 0.75f);
        c.drawPath(p, stroke);
        c.drawLine(cx - s * 0.35f, cy, cx + s * 0.8f, cy, stroke);
        stroke.setStrokeCap(Paint.Cap.BUTT);
    }

    private void drawThemePanel(Canvas c, Theme th) {
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(0xD8000000);
        c.drawRect(0f, 0f, DW, DH, fill);

        fill.setColor(withAlpha(th.panelFill, 252));
        c.drawRoundRect(rThemePanel, 20f, 20f, fill);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(1.4f);
        stroke.setColor(withAlpha(th.accent, 180));
        c.drawRoundRect(rThemePanel, 20f, 20f, stroke);

        txt(c, "Tema colori", 512f, 156f, 24f, th.text, true, Paint.Align.CENTER);

        for (int i = 0; i < rThemeChip.length; i++) {
            Theme t = Theme.ALL[i];
            RectF r = rThemeChip[i];
            boolean sel = i == themeIndex;
            fill.setColor(withAlpha(t.accent, sel ? 70 : 22));
            c.drawRoundRect(r, 12f, 12f, fill);
            stroke.setStrokeWidth(sel ? 2f : 1.1f);
            stroke.setColor(withAlpha(t.accent, sel ? 240 : 130));
            c.drawRoundRect(r, 12f, 12f, stroke);
            fill.setColor(t.accent2);
            c.drawCircle(r.left + 26f, r.centerY(), 11f, fill);
            fill.setColor(t.accent);
            c.drawCircle(r.left + 44f, r.centerY(), 11f, fill);
            txt(c, t.name, r.left + 64f, r.centerY() + 6f, 17f,
                    sel ? t.accent : th.text, true, Paint.Align.LEFT);
        }

        button(c, rThemeClose, th, "Chiudi", false);
    }

    private void drawRail(Canvas c, Theme th) {
        panel(c, rRail, th, 18f);
        String[] names = {"Musica", "Chiamate", "Bluetooth", "Audio"};
        for (int i = 0; i < rTab.length; i++) {
            RectF r = rTab[i];
            boolean sel = page == i;
            if (sel) {
                fill.setStyle(Paint.Style.FILL);
                fill.setShader(new LinearGradient(r.left, 0f, r.right, 0f,
                        withAlpha(th.accent, 205), withAlpha(th.accent2, 205), Shader.TileMode.CLAMP));
                c.drawRoundRect(r, 14f, 14f, fill);
                fill.setShader(null);
            }
            int color = sel ? th.bgBottom : th.text;
            float cx = r.centerX();
            float cy = r.top + 32f;
            if (i == PAGE_MUSIC) {
                drawNote(c, cx, cy, 13f, color);
            } else if (i == PAGE_PHONE) {
                drawHandset(c, cx, cy, 13f, color);
            } else if (i == PAGE_BT) {
                drawBtIcon(c, cx, cy, 13f, color);
            } else {
                drawSpeaker(c, cx, cy, 13f, color, false);
            }
            txtFitted(c, names[i], cx, r.top + 68f, 14f, r.width() - 8f,
                    color, true, Paint.Align.CENTER);
        }
    }

    private void drawMini(Canvas c, Theme th, float t) {
        panel(c, rMini, th, 16f);
        Music.Track tr = player.current();

        drawArt(c, rMiniArt, th, t);

        txtFitted(c, tr != null ? tr.title : "Nessun brano", 94f, 551f, 18f, 300f,
                th.text, true, Paint.Align.LEFT);
        String sub = tr != null && tr.artist.length() > 0 ? tr.artist
                : (tracks.isEmpty() ? "Libreria vuota" : "Scegli un brano dalla coda");
        txtFitted(c, sub, 94f, 574f, 14f, 300f, th.textDim, false, Paint.Align.LEFT);

        boolean playing = player.isPlaying() || player.wantsPlay();
        drawCircleIcon(c, rMiniPrev, th, 0);
        drawCircleIcon(c, rMiniPlay, th, 1);
        drawCircleIcon(c, rMiniNext, th, 2);
        if (playing) {
            drawPause(c, rMiniPlay.centerX(), rMiniPlay.centerY(), 13f, th.text);
        } else {
            drawPlay(c, rMiniPlay.centerX(), rMiniPlay.centerY(), 13f, true, th.text);
        }

        int dur = player.duration();
        int pos = seeking ? seekPreview : player.position();
        float k = dur > 0 ? Math.max(0f, Math.min(1f, pos / (float) dur)) : 0f;

        fill.setStyle(Paint.Style.FILL);
        fill.setColor(withAlpha(th.textDim, 70));
        c.drawRoundRect(new RectF(598f, 550f, 820f, 556f), 3f, 3f, fill);
        if (k > 0.01f) {
            fill.setShader(new LinearGradient(598f, 0f, 820f, 0f,
                    withAlpha(th.accent2, 240), th.accent, Shader.TileMode.CLAMP));
            c.drawRoundRect(new RectF(598f, 550f, 598f + 222f * k, 556f), 3f, 3f, fill);
            fill.setShader(null);
        }
        fill.setColor(0xFFFFFFFF);
        c.drawCircle(598f + 222f * k, 553f, 5f, fill);

        txt(c, Music.formatTime(pos), 598f, 581f, 12f, th.textDim, false, Paint.Align.LEFT);
        txt(c, Music.formatTime(dur), 820f, 581f, 12f, th.textDim, false, Paint.Align.RIGHT);

        drawSpeaker(c, 850f, 553f, 12f, th.text, volume == 0);

        fill.setColor(withAlpha(th.textDim, 70));
        c.drawRoundRect(new RectF(874f, 551f, 1000f, 555f), 2f, 2f, fill);
        float vx = 874f + 126f * volume / 100f;
        if (vx > 876f) {
            fill.setShader(new LinearGradient(874f, 0f, vx, 0f,
                    withAlpha(th.accent2, 240), th.accent, Shader.TileMode.CLAMP));
            c.drawRoundRect(new RectF(874f, 551f, vx, 555f), 2f, 2f, fill);
            fill.setShader(null);
        }
        fill.setColor(0xFFFFFFFF);
        c.drawCircle(vx, 553f, 6f, fill);
    }

    // ------------------------------------------------------------------
    // Pagina musica
    // ------------------------------------------------------------------

    private void drawMusic(Canvas c, Theme th, float t) {
        Music.Track tr = player.current();
        panel(c, rMusicCard, th, 20f);

        label(c, "IN RIPRODUZIONE", 148f, 116f, th);
        drawArt(c, rArt, th, t);

        txtFitted(c, tr != null ? tr.title : "Nessun brano in riproduzione", 388f, 168f, 30f, 292f,
                th.text, true, Paint.Align.LEFT);
        txtFitted(c, tr != null && tr.artist.length() > 0 ? tr.artist : "\u2014", 388f, 198f, 19f, 292f,
                th.textDim, false, Paint.Align.LEFT);
        txtFitted(c, tr != null ? tr.album : "", 388f, 220f, 14f, 292f,
                withAlpha(th.textDim, 190), false, Paint.Align.LEFT);

        AudioIo.Out bt = btOutput();
        String source;
        if (bt != null) {
            source = "BLUETOOTH \u00B7 " + bt.name;
        } else {
            AudioIo.Out spk = speakerOutput();
            source = "ALTOPARLANTE" + (spk != null ? " \u00B7 " + spk.name : "");
        }
        chip(c, new RectF(388f, 230f, 388f + Math.min(280f, 40f + source.length() * 8f), 258f),
                th, source, bt != null);

        int dur = player.duration();
        int pos = seeking ? seekPreview : player.position();
        float k = dur > 0 ? Math.max(0f, Math.min(1f, pos / (float) dur)) : 0f;

        fill.setStyle(Paint.Style.FILL);
        fill.setColor(withAlpha(th.textDim, 70));
        c.drawRoundRect(new RectF(388f, 276f, 680f, 284f), 4f, 4f, fill);
        if (k > 0.01f) {
            fill.setShader(new LinearGradient(388f, 0f, 680f, 0f,
                    withAlpha(th.accent2, 240), th.accent, Shader.TileMode.CLAMP));
            c.drawRoundRect(new RectF(388f, 276f, 388f + 292f * k, 284f), 4f, 4f, fill);
            fill.setShader(null);
        }
        fill.setColor(0xFFFFFFFF);
        c.drawCircle(388f + 292f * k, 280f, 7f, fill);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(2.4f);
        stroke.setColor(withAlpha(th.accent, 220));
        c.drawCircle(388f + 292f * k, 280f, 10f, stroke);

        txt(c, Music.formatTime(pos), 388f, 316f, 14f, th.textDim, false, Paint.Align.LEFT);
        txt(c, Music.formatTime(dur), 680f, 316f, 14f, th.textDim, false, Paint.Align.RIGHT);

        boolean playing = player.isPlaying() || player.wantsPlay();
        drawSmallButton(c, rMusicBtn[0], th, player.shuffle(), 0, playing);
        drawRoundButton(c, rMusicBtn[1], th, false, 1);
        drawRoundButton(c, rMusicBtn[2], th, true, playing ? 3 : 2);
        drawRoundButton(c, rMusicBtn[3], th, false, 4);
        drawSmallButton(c, rMusicBtn[4], th, player.repeatAll(), 5, playing);

        if (spectrumOn) {
            fill.setStyle(Paint.Style.FILL);
            for (int i = 0; i < SPEC_N; i++) {
                float v = specA[i];
                float h = 5f + v * 74f;
                float x = 150f + i * 15f;
                fill.setColor(withAlpha(th.accent, (int) (40 + 150 * v)));
                c.drawRoundRect(new RectF(x, 478f - h, x + 6f, 478f), 3f, 3f, fill);
            }
        } else {
            txt(c, "Spettro spento", rSpec.centerX(), 448f, 15f, th.textDim, false, Paint.Align.CENTER);
        }

        drawPlaylist(c, th);
    }

    private void drawPlaylist(Canvas c, Theme th) {
        panel(c, rPlayCard, th, 20f);
        label(c, "IN CODA", 736f, 126f, th);
        txt(c, tracks.size() + " brani", 852f, 126f, 12f, th.textDim, false, Paint.Align.RIGHT);
        chip(c, rPlRefresh, th, "Aggiorna", true);

        if (tracks.isEmpty()) {
            txtFitted(c, libraryHint.length() > 0 ? libraryHint : "Libreria vuota",
                    860f, 260f, 16f, 260f, th.textDim, false, Paint.Align.CENTER);
            txtFitted(c, "Consenti i file audio per vedere", 860f, 288f, 13f, 260f,
                    withAlpha(th.textDim, 170), false, Paint.Align.CENTER);
            txtFitted(c, "la musica qui", 860f, 306f, 13f, 260f,
                    withAlpha(th.textDim, 170), false, Paint.Align.CENTER);
            return;
        }

        int cur = player.index();
        for (int i = 0; i < rPlRow.length; i++) {
            int idx = plOffset + i;
            if (idx >= tracks.size()) {
                break;
            }
            Music.Track tr = tracks.get(idx);
            RectF r = rPlRow[i];
            boolean sel = idx == cur;
            if (sel) {
                fill.setStyle(Paint.Style.FILL);
                fill.setColor(withAlpha(th.accent, 40));
                c.drawRoundRect(r, 8f, 8f, fill);
            }
            txt(c, String.valueOf(idx + 1), 736f, r.centerY() + 5f, 12f,
                    sel ? th.accent : withAlpha(th.textDim, 170), true, Paint.Align.LEFT);
            txtFitted(c, tr.title, 758f, r.centerY() + 5f, 16f, 186f,
                    sel ? th.accent : th.text, sel, Paint.Align.LEFT);
            txt(c, Music.formatTime((int) tr.duration), 984f, r.centerY() + 4f, 11f,
                    withAlpha(th.textDim, 170), false, Paint.Align.RIGHT);
        }

        if (tracks.size() > rPlRow.length) {
            float trackTop = 140f;
            float trackH = rPlRow.length * 38f - 4f;
            fill.setColor(withAlpha(th.textDim, 45));
            c.drawRoundRect(new RectF(996f, trackTop, 1000f, trackTop + trackH), 2f, 2f, fill);
            float ratio = rPlRow.length / (float) tracks.size();
            float thumbH = Math.max(24f, trackH * ratio);
            float maxOff = Math.max(1, tracks.size() - rPlRow.length);
            float ty = trackTop + (trackH - thumbH) * plOffset / maxOff;
            fill.setColor(withAlpha(th.accent, 160));
            c.drawRoundRect(new RectF(996f, ty, 1000f, ty + thumbH), 2f, 2f, fill);
        }
    }

    // ------------------------------------------------------------------
    // Pagina chiamate
    // ------------------------------------------------------------------

    private void drawPhone(Canvas c, Theme th) {
        panel(c, rDialCard, th, 20f);
        label(c, "CHIAMATA", 148f, 122f, th);

        fill.setStyle(Paint.Style.FILL);
        fill.setColor(withAlpha(0x000000, 90));
        c.drawRoundRect(rDialText, 14f, 14f, fill);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(1.1f);
        stroke.setColor(withAlpha(th.panelStroke, 170));
        c.drawRoundRect(rDialText, 14f, 14f, stroke);

        if (dial.length() == 0) {
            txt(c, "Digita il numero", 162f, 168f, 17f, withAlpha(th.textDim, 190),
                    false, Paint.Align.LEFT);
        } else {
            txtFitted(c, dial, 396f, 170f, 28f, 232f, th.text, true, Paint.Align.RIGHT);
        }
        drawBackspace(c, rBackspace.centerX(), rBackspace.centerY(), 11f,
                dial.length() > 0 ? th.text : withAlpha(th.textDim, 120));

        String[] keys = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "*", "0", "#"};
        String[] subs = {"", "ABC", "DEF", "GHI", "JKL", "MNO", "PQRS", "TUV", "WXYZ", "", "+", ""};
        for (int i = 0; i < rKey.length; i++) {
            RectF r = rKey[i];
            fill.setColor(withAlpha(0xFFFFFF, 10));
            c.drawRoundRect(r, 12f, 12f, fill);
            stroke.setStrokeWidth(1.1f);
            stroke.setColor(withAlpha(th.panelStroke, 150));
            c.drawRoundRect(r, 12f, 12f, stroke);
            txt(c, keys[i], r.centerX(), r.top + 32f, 22f, th.text, true, Paint.Align.CENTER);
            if (subs[i].length() > 0) {
                txt(c, subs[i], r.centerX(), r.top + 48f, 10f, withAlpha(th.textDim, 190),
                        false, Paint.Align.CENTER);
            }
        }

        boolean ready = dial.length() > 0;
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(ready ? 0xFF2BD46B : withAlpha(0x2BD46B, 40));
        c.drawRoundRect(rCallBtn, 16f, 16f, fill);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(1.4f);
        stroke.setColor(ready ? 0xFF2BD46B : withAlpha(0x2BD46B, 90));
        c.drawRoundRect(rCallBtn, 16f, 16f, stroke);
        int callColor = ready ? 0xFF04220F : withAlpha(0xFF04220F, 140);
        drawHandset(c, rCallBtn.left + 44f, rCallBtn.centerY(), 12f, callColor);
        txt(c, "CHIAMA", rCallBtn.left + 74f, rCallBtn.centerY() + 8f, 20f, callColor,
                true, Paint.Align.LEFT);
        txt(c, hasSco ? "su Bluetooth" : "dall'autoradio", rCallBtn.right - 16f,
                rCallBtn.centerY() + 6f, 12f, callColor, false, Paint.Align.RIGHT);

        drawPhoneList(c, th);
    }

    private void drawPhoneList(Canvas c, Theme th) {
        panel(c, rPhoneCard, th, 20f);
        chip(c, rTabRecent, th, "Recenti", listMode == 0);
        chip(c, rTabContacts, th, "Rubrica", listMode == 1);
        chip(c, rListRefresh, th, "Aggiorna", false);

        List<Calls.Entry> items = list();
        if (items.isEmpty()) {
            String hint;
            if (listMode == 0) {
                hint = canReadCallLog() ? "Nessuna chiamata recente"
                        : "Consenti il registro chiamate";
            } else {
                hint = canReadContacts() ? "Nessun contatto" : "Consenti i contatti";
            }
            txt(c, hint, rPhoneCard.centerX(), 290f, 16f, th.textDim, false, Paint.Align.CENTER);
            return;
        }

        for (int i = 0; i < rListRow.length; i++) {
            int idx = listOffset + i;
            if (idx >= items.size()) {
                break;
            }
            Calls.Entry e = items.get(idx);
            RectF r = rListRow[i];
            fill.setColor(withAlpha(0xFFFFFF, 9));
            c.drawRoundRect(r, 8f, 8f, fill);

            String name = e.name.length() > 0 ? e.name : e.number;
            txtFitted(c, name, 518f, r.centerY() + 0f, 17f, 300f, th.text, true, Paint.Align.LEFT);
            String sub = e.name.length() > 0 ? e.number : "";
            if (listMode == 0) {
                String type = Calls.typeName(e.type);
                sub = sub + (sub.length() > 0 ? "  \u00B7  " : "") + type
                        + (e.detail.length() > 0 ? "  " + e.detail : "");
            }
            txtFitted(c, sub, 518f, r.centerY() + 15f, 12f, 380f,
                    withAlpha(th.textDim, 200), false, Paint.Align.LEFT);

            drawHandset(c, 962f, r.centerY(), 11f, th.accent);
        }

        if (items.size() > rListRow.length) {
            float trackTop = 152f;
            float trackH = rListRow.length * 38f - 4f;
            fill.setColor(withAlpha(th.textDim, 45));
            c.drawRoundRect(new RectF(994f, trackTop, 998f, trackTop + trackH), 2f, 2f, fill);
            float thumbH = Math.max(24f, trackH * rListRow.length / (float) items.size());
            float maxOff = Math.max(1, items.size() - rListRow.length);
            float ty = trackTop + (trackH - thumbH) * listOffset / maxOff;
            fill.setColor(withAlpha(th.accent, 160));
            c.drawRoundRect(new RectF(994f, ty, 998f, ty + thumbH), 2f, 2f, fill);
        }
    }

    // ------------------------------------------------------------------
    // Pagina bluetooth
    // ------------------------------------------------------------------

    private void drawBt(Canvas c, Theme th, float t) {
        panel(c, rDevCard, th, 20f);
        label(c, "DISPOSITIVI ASSOCIATI", 148f, 128f, th);
        txt(c, bt.devices().size() + " dispositivi", 640f, 128f, 12f,
                th.textDim, false, Paint.Align.RIGHT);

        List<BtLink.Dev> devs = bt.devices();
        if (devs.isEmpty()) {
            txt(c, bt.available() ? "Nessun dispositivo associato" : "Bluetooth non disponibile",
                    rDevCard.centerX(), 290f, 17f, th.textDim, false, Paint.Align.CENTER);
            txt(c, "Associa l'auto dalle Impostazioni Bluetooth",
                    rDevCard.centerX(), 318f, 13f, withAlpha(th.textDim, 180), false,
                    Paint.Align.CENTER);
        }

        for (int i = 0; i < rDevRow.length; i++) {
            int idx = devOffset + i;
            if (idx >= devs.size()) {
                break;
            }
            BtLink.Dev d = devs.get(idx);
            RectF r = rDevRow[i];
            boolean selected = d.connected();
            fill.setStyle(Paint.Style.FILL);
            fill.setColor(selected ? withAlpha(th.accent, 34) : withAlpha(0xFFFFFF, 9));
            c.drawRoundRect(r, 12f, 12f, fill);
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeWidth(selected ? 1.8f : 1.1f);
            stroke.setColor(selected ? withAlpha(th.accent, 210) : withAlpha(th.panelStroke, 150));
            c.drawRoundRect(r, 12f, 12f, stroke);

            drawDeviceIcon(c, 172f, r.centerY(), 14f, d.major, selected ? th.accent : th.text);

            txtFitted(c, d.name, 200f, r.top + 24f, 18f, 230f, th.text, true, Paint.Align.LEFT);
            txtFitted(c, d.address, 200f, r.top + 42f, 11f, 230f,
                    withAlpha(th.textDim, 200), false, Paint.Align.LEFT);

            RectF a2 = new RectF(444f, r.centerY() - 12f, 512f, r.centerY() + 12f);
            RectF a1 = new RectF(518f, r.centerY() - 12f, 586f, r.centerY() + 12f);
            chipState(c, a2, th, "A2DP", d.a2dp);
            chipState(c, a1, th, "HFP", d.hfp);

            if (d.connected()) {
                fill.setColor(0xFF37E58A);
                c.drawCircle(624f, r.centerY(), 6f, fill);
            }
        }

        if (devs.size() > rDevRow.length) {
            float trackTop = 142f;
            float trackH = rDevRow.length * 58f - 4f;
            fill.setColor(withAlpha(th.textDim, 45));
            c.drawRoundRect(new RectF(648f, trackTop, 652f, trackTop + trackH), 2f, 2f, fill);
            float thumbH = Math.max(26f, trackH * rDevRow.length / (float) devs.size());
            float maxOff = Math.max(1, devs.size() - rDevRow.length);
            float ty = trackTop + (trackH - thumbH) * devOffset / maxOff;
            fill.setColor(withAlpha(th.accent, 160));
            c.drawRoundRect(new RectF(648f, ty, 652f, ty + thumbH), 2f, 2f, fill);
        }

        drawConnectedCard(c, th, t);
        drawBtButtons(c, th);
    }

    private void drawConnectedCard(Canvas c, Theme th, float t) {
        panel(c, rConnCard, th, 20f);
        label(c, "COLLEGATO", 700f, 126f, th);

        BtLink.Dev d = bt.connected();
        if (d == null) {
            txt(c, bt.pairedCount() > 0 ? bt.pairedCount() + " associati, nessun collegamento"
                            : "Nessun dispositivo",
                    700f, 162f, 18f, th.text, true, Paint.Align.LEFT);
            wrap(c, !bt.enabled()
                            ? "Il Bluetooth e' spento. Attivalo dalle Impostazioni."
                            : (!bt.profilesReady()
                            ? "Questa testata non espone A2DP/HFP all'app (stato n/d). Per il collegamento usa Impostazioni Bluetooth."
                            : "Apri Impostazioni Bluetooth e collega l'auto."),
                    700f, 196f, 13f, 280f, withAlpha(th.textDim, 210), 18f);
            return;
        }

        txtFitted(c, d.name, 700f, 162f, 24f, 280f, th.text, true, Paint.Align.LEFT);
        txtFitted(c, d.address, 700f, 184f, 12f, 280f, withAlpha(th.textDim, 210), false,
                Paint.Align.LEFT);

        chipState(c, new RectF(700f, 194f, 766f, 218f), th, "A2DP", d.a2dp);
        chipState(c, new RectF(772f, 194f, 838f, 218f), th, "HFP", d.hfp);

        String route = "Audio su " + AudioIo.routeName(ctx);
        txtFitted(c, route, 700f, 246f, 14f, 280f, th.textDim, false,
                Paint.Align.LEFT);

        if (!bt.profilesReady()) {
            txtFitted(c, "stato profili n/d", 700f, 266f, 12f, 280f,
                    withAlpha(th.textDim, 180), false, Paint.Align.LEFT);
        }

        float pulse = 0.5f + 0.5f * (float) Math.sin(t * 2.2f);
        fill.setColor(withAlpha(0xFF37E58A, (int) (120 + 120 * pulse)));
        c.drawCircle(972f, 116f, 6f, fill);
    }

    private void drawBtButtons(Canvas c, Theme th) {
        panel(c, rBtCard, th, 20f);
        label(c, "AZIONI", 696f, 334f, th);
        button(c, rBtBtn[0], th, "Impostazioni Bluetooth", true);
        button(c, rBtBtn[1], th, bt.enabled() ? "Disattiva Bluetooth" : "Attiva Bluetooth", false);
        button(c, rBtBtn[2], th, "Diagnostica", false);
    }

    // ------------------------------------------------------------------
    // Pagina audio
    // ------------------------------------------------------------------

    private void drawAudio(Canvas c, Theme th, float t) {
        panel(c, rAudioCard, th, 20f);
        label(c, "AUDIO E SECONDO PIANO", 148f, 126f, th);

        String outName = audioOutLabel();

        String[] names = {
                "Uscita audio",
                "Chiamate su Bluetooth",
                "Pausa per gli audio di WhatsApp",
                "Abbassa il volume invece",
                "Riprendi dopo l'audio",
                "Spettro",
                "Tema"
        };
        String[] values = {
                outName,
                callsBt ? (hasSco ? "Attivo" : "Canale assente") : "Spento",
                player.pauseForOthers() ? "Attivo" : "Spento",
                player.duckInsteadOfPause() ? "Attivo" : "Spento",
                player.resumeAfterFocus() ? "Attivo" : "Spento",
                spectrumOn ? "Attivo" : "Spento",
                th.name
        };

        for (int i = 0; i < names.length; i++) {
            RectF r = rAudioRow[i];
            if (i % 2 == 0) {
                fill.setStyle(Paint.Style.FILL);
                fill.setColor(withAlpha(0xFFFFFF, 8));
                c.drawRoundRect(r, 10f, 10f, fill);
            }
            txtFitted(c, names[i], 160f, r.centerY() + 6f, 16f, 320f, th.text, false,
                    Paint.Align.LEFT);
            chip(c, new RectF(500f, r.centerY() - 13f, 648f, r.centerY() + 13f),
                    th, values[i], i == 0 ? player.sink() != null : !"Spento".equals(values[i]));
        }

        RectF r = rAudioRow[7];
        txt(c, "Volume di sistema", 160f, r.centerY() + 6f, 16f, th.text, false, Paint.Align.LEFT);
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(withAlpha(th.textDim, 70));
        c.drawRoundRect(new RectF(480f, r.centerY() - 4f, 648f, r.centerY() + 4f), 4f, 4f, fill);
        float vx = 480f + 168f * volume / 100f;
        if (vx > 482f) {
            fill.setShader(new LinearGradient(480f, 0f, vx, 0f,
                    withAlpha(th.accent2, 240), th.accent, Shader.TileMode.CLAMP));
            c.drawRoundRect(new RectF(480f, r.centerY() - 4f, vx, r.centerY() + 4f), 4f, 4f, fill);
            fill.setShader(null);
        }
        fill.setColor(0xFFFFFFFF);
        c.drawCircle(vx, r.centerY(), 7f, fill);

        drawInfoCard(c, th, t);
    }

    private String labelOfSink() {
        return player.sink() != null ? AudioIo.label(player.sink().getType()) : "Altoparlante";
    }

    private void drawInfoCard(Canvas c, Theme th, float t) {
        panel(c, rInfoCard, th, 20f);
        label(c, "STATO", 720f, 126f, th);

        boolean running = player.isPlaying() || player.wantsPlay();
        txt(c, running ? "Servizio in primo piano" : "Servizio in pausa", 720f, 158f, 15f,
                running ? th.text : withAlpha(th.textDim, 190), true, Paint.Align.LEFT);

        BtLink.Dev d = bt.connected();
        txtFitted(c, "Uscita: " + audioOutLabel(), 720f, 182f, 13f, 268f,
                withAlpha(th.textDim, 210), false, Paint.Align.LEFT);
        String callState = !callsBt ? "spente" : (hasSco ? "pronte" : "canale assente");
        txtFitted(c, "Chiamate BT: " + callState, 720f, 204f, 13f, 268f,
                withAlpha(th.textDim, 210), false, Paint.Align.LEFT);

        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(1f);
        stroke.setColor(withAlpha(th.panelStroke, 140));
        c.drawLine(720f, 220f, 988f, 220f, stroke);

        wrap(c, "La musica resta in riproduzione anche quando usi altre app: il servizio "
                        + "continua e riprende dopo gli audio di WhatsApp o di altre app.",
                720f, 246f, 13f, 268f, withAlpha(th.textDim, 200), 19f);

        String a2dp = !bt.profilesReady() ? "A2DP n/d su questa testata"
                : (bt.audioDevice() != null ? "A2DP collegato" : "A2DP disponibile, nessun collegamento");
        txtFitted(c, a2dp, 720f, 340f, 13f, 268f,
                bt.profilesReady() && bt.audioDevice() != null ? th.accent
                        : withAlpha(th.textDim, 180), true, Paint.Align.LEFT);

        button(c, rInfoBtn[0], th, "Impostazioni Bluetooth", true);
        button(c, rInfoBtn[1], th, "Impostazioni audio", false);
    }

    // ------------------------------------------------------------------
    // Avviso in basso
    // ------------------------------------------------------------------

    private void drawToast(Canvas c, Theme th) {
        textP.setTypeface(tfBold);
        textP.setTextSize(16f);
        float w = Math.min(660f, textP.measureText(toastText) + 48f);
        RectF r = new RectF(512f - w / 2f, 462f, 512f + w / 2f, 500f);
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(withAlpha(th.panelFill, 248));
        c.drawRoundRect(r, 14f, 14f, fill);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(1.2f);
        stroke.setColor(withAlpha(th.accent, 200));
        c.drawRoundRect(r, 14f, 14f, stroke);
        txtFitted(c, toastText, 512f, 490f, 16f, w - 28f, th.text, true, Paint.Align.CENTER);
    }

    private void notice(String s) {
        toastText = s;
        toastUntil = SystemClock.uptimeMillis() + 2400L;
        invalidate();
    }

    // ------------------------------------------------------------------
    // Icone
    // ------------------------------------------------------------------

    private void drawArt(Canvas c, RectF r, Theme th, float t) {
        fill.setStyle(Paint.Style.FILL);
        fill.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom,
                withAlpha(th.accent2, 215), withAlpha(th.accent, 55), Shader.TileMode.CLAMP));
        c.drawRoundRect(r, r.width() * 0.12f, r.width() * 0.12f, fill);
        fill.setShader(null);

        stroke.setStyle(Paint.Style.STROKE);
        for (int i = 0; i < 3; i++) {
            float p = (t * 0.22f + i / 3f) % 1f;
            float rad = r.width() * (0.18f + 0.42f * p);
            stroke.setStrokeWidth(1.4f);
            stroke.setColor(withAlpha(0xFFFFFF, (int) (40 * (1f - p)) + 6));
            c.drawCircle(r.centerX(), r.centerY(), rad, stroke);
        }
        drawNote(c, r.centerX(), r.centerY() - 4f, r.width() * 0.2f, withAlpha(0xFFFFFF, 235));

        stroke.setStrokeWidth(1.4f);
        stroke.setColor(withAlpha(th.accent, 210));
        c.drawRoundRect(r, r.width() * 0.12f, r.width() * 0.12f, stroke);
    }

    private void drawBtIcon(Canvas c, float cx, float cy, float r, int color) {
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(Math.max(1.6f, r * 0.18f));
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setColor(color);
        Path p = new Path();
        p.moveTo(cx, cy - r);
        p.lineTo(cx + r * 0.62f, cy - r * 0.45f);
        p.lineTo(cx - r * 0.62f, cy + r * 0.45f);
        p.moveTo(cx, cy + r);
        p.lineTo(cx + r * 0.62f, cy + r * 0.45f);
        p.lineTo(cx - r * 0.62f, cy - r * 0.45f);
        p.moveTo(cx, cy - r);
        p.lineTo(cx, cy + r);
        c.drawPath(p, stroke);
        stroke.setStrokeCap(Paint.Cap.BUTT);
    }

    private void drawNote(Canvas c, float cx, float cy, float r, int color) {
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(color);
        c.drawCircle(cx - r * 0.42f, cy + r * 0.55f, r * 0.34f, fill);
        c.drawCircle(cx + r * 0.55f, cy + r * 0.25f, r * 0.34f, fill);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(Math.max(1.5f, r * 0.2f));
        stroke.setColor(color);
        c.drawLine(cx - r * 0.08f, cy + r * 0.55f, cx - r * 0.08f, cy - r * 0.8f, stroke);
        c.drawLine(cx + r * 0.88f, cy + r * 0.25f, cx + r * 0.88f, cy - r * 0.85f, stroke);
        c.drawLine(cx - r * 0.08f, cy - r * 0.8f, cx + r * 0.88f, cy - r * 0.95f, stroke);
    }

    private void drawHandset(Canvas c, float cx, float cy, float r, int color) {
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(Math.max(2f, r * 0.62f));
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setColor(color);
        c.drawArc(new RectF(cx - r * 0.95f, cy - r * 0.95f, cx + r * 0.95f, cy + r * 0.95f),
                172f, 136f, false, stroke);
        stroke.setStrokeCap(Paint.Cap.BUTT);
    }

    private void drawSpeaker(Canvas c, float cx, float cy, float s, int color, boolean muted) {
        Path p = new Path();
        p.moveTo(cx - s * 0.95f, cy - s * 0.34f);
        p.lineTo(cx - s * 0.5f, cy - s * 0.34f);
        p.lineTo(cx + s * 0.02f, cy - s * 0.9f);
        p.lineTo(cx + s * 0.02f, cy + s * 0.9f);
        p.lineTo(cx - s * 0.5f, cy + s * 0.34f);
        p.lineTo(cx - s * 0.95f, cy + s * 0.34f);
        p.close();
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(color);
        c.drawPath(p, fill);

        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(2f);
        stroke.setColor(color);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        if (muted) {
            c.drawLine(cx + s * 0.35f, cy - s * 0.35f, cx + s * 1.0f, cy + s * 0.35f, stroke);
            c.drawLine(cx + s * 1.0f, cy - s * 0.35f, cx + s * 0.35f, cy + s * 0.35f, stroke);
        } else {
            c.drawArc(new RectF(cx - s * 0.1f, cy - s * 0.6f, cx + s * 0.85f, cy + s * 0.6f),
                    -60f, 120f, false, stroke);
            c.drawArc(new RectF(cx - s * 0.05f, cy - s * 0.95f, cx + s * 1.25f, cy + s * 0.95f),
                    -55f, 110f, false, stroke);
        }
        stroke.setStrokeCap(Paint.Cap.BUTT);
    }

    private void drawGear(Canvas c, float cx, float cy, float r, int color) {
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(2.4f);
        stroke.setColor(color);
        c.drawCircle(cx, cy, r * 0.55f, stroke);
        for (int i = 0; i < 8; i++) {
            double a = Math.toRadians(i * 45.0);
            float x1 = cx + (float) Math.cos(a) * r * 0.8f;
            float y1 = cy + (float) Math.sin(a) * r * 0.8f;
            float x2 = cx + (float) Math.cos(a) * r * 1.05f;
            float y2 = cy + (float) Math.sin(a) * r * 1.05f;
            c.drawLine(x1, y1, x2, y2, stroke);
        }
    }

    private void drawPalette(Canvas c, float cx, float cy, float r, Theme th) {
        RectF o = new RectF(cx - r, cy - r, cx + r, cy + r);
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(withAlpha(th.accent, 235));
        c.drawArc(o, 200f, 120f, true, fill);
        fill.setColor(0xFFFF6A88);
        c.drawArc(o, 320f, 120f, true, fill);
        fill.setColor(0xFF7CD86B);
        c.drawArc(o, 80f, 120f, true, fill);
        fill.setColor(withAlpha(th.bgBottom, 255));
        c.drawCircle(cx, cy, r * 0.34f, fill);
    }

    private void drawBackspace(Canvas c, float cx, float cy, float r, int color) {
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(2.4f);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setColor(color);
        Path p = new Path();
        p.moveTo(cx + r * 0.5f, cy - r * 0.8f);
        p.lineTo(cx - r * 0.6f, cy);
        p.lineTo(cx + r * 0.5f, cy + r * 0.8f);
        c.drawPath(p, stroke);
        stroke.setStrokeCap(Paint.Cap.BUTT);
    }

    private void drawDeviceIcon(Canvas c, float cx, float cy, float r, int major, int color) {
        if (major == 0x0200) {
            drawHandset(c, cx, cy, r, color);
        } else if (major == 0x0100) {
            fill.setStyle(Paint.Style.FILL);
            fill.setColor(color);
            c.drawRoundRect(new RectF(cx - r, cy - r * 0.6f, cx + r, cy + r * 0.25f), 3f, 3f, fill);
            c.drawRect(new RectF(cx - r * 0.3f, cy + r * 0.25f, cx + r * 0.3f, cy + r * 0.6f), fill);
        } else {
            drawHeadphones(c, cx, cy, r, color);
        }
    }

    private void drawHeadphones(Canvas c, float cx, float cy, float r, int color) {
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(Math.max(1.6f, r * 0.22f));
        stroke.setColor(color);
        c.drawArc(new RectF(cx - r, cy - r * 1.05f, cx + r, cy + r * 0.85f), 180f, 180f, false, stroke);
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(color);
        c.drawRoundRect(new RectF(cx - r, cy - r * 0.15f, cx - r * 0.52f, cy + r * 0.78f), 4f, 4f, fill);
        c.drawRoundRect(new RectF(cx + r * 0.52f, cy - r * 0.15f, cx + r, cy + r * 0.78f), 4f, 4f, fill);
    }

    private void drawPlay(Canvas c, float cx, float cy, float s, boolean right, int color) {
        Path p = new Path();
        if (right) {
            p.moveTo(cx - s * 0.5f, cy - s * 0.85f);
            p.lineTo(cx + s * 0.75f, cy);
            p.lineTo(cx - s * 0.5f, cy + s * 0.85f);
        } else {
            p.moveTo(cx + s * 0.5f, cy - s * 0.85f);
            p.lineTo(cx - s * 0.75f, cy);
            p.lineTo(cx + s * 0.5f, cy + s * 0.85f);
        }
        p.close();
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(color);
        c.drawPath(p, fill);
    }

    private void drawPause(Canvas c, float cx, float cy, float s, int color) {
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(color);
        c.drawRoundRect(new RectF(cx - s * 0.55f, cy - s * 0.8f, cx - s * 0.15f, cy + s * 0.8f),
                2f, 2f, fill);
        c.drawRoundRect(new RectF(cx + s * 0.15f, cy - s * 0.8f, cx + s * 0.55f, cy + s * 0.8f),
                2f, 2f, fill);
    }

    private void drawShuffle(Canvas c, float cx, float cy, float r, int color) {
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(2f);
        stroke.setColor(color);
        c.drawLine(cx - r, cy - r * 0.55f, cx + r * 0.55f, cy + r * 0.55f, stroke);
        c.drawLine(cx - r, cy + r * 0.55f, cx + r * 0.55f, cy - r * 0.55f, stroke);
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(color);
        Path p = new Path();
        p.moveTo(cx + r * 0.9f, cy + r * 0.8f);
        p.lineTo(cx + r * 0.3f, cy + r * 0.8f);
        p.lineTo(cx + r * 0.9f, cy + r * 0.2f);
        p.close();
        c.drawPath(p, fill);
        Path q = new Path();
        q.moveTo(cx + r * 0.9f, cy - r * 0.2f);
        q.lineTo(cx + r * 0.3f, cy - r * 0.8f);
        q.lineTo(cx + r * 0.9f, cy - r * 0.8f);
        q.close();
        c.drawPath(q, fill);
    }

    private void drawRepeat(Canvas c, float cx, float cy, float r, int color) {
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(2f);
        stroke.setColor(color);
        c.drawArc(new RectF(cx - r, cy - r, cx + r, cy + r), 40f, 280f, false, stroke);
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(color);
        Path p = new Path();
        p.moveTo(cx + r * 0.95f, cy - r * 0.55f);
        p.lineTo(cx + r * 0.35f, cy - r * 0.55f);
        p.lineTo(cx + r * 0.95f, cy + r * 0.05f);
        p.close();
        c.drawPath(p, fill);
    }

    private void drawRoundButton(Canvas c, RectF r, Theme th, boolean big, int icon) {
        float rad = r.width() / 2f;
        fill.setStyle(Paint.Style.FILL);
        if (big) {
            fill.setShader(new RadialGradient(r.centerX(), r.centerY() - rad * 0.3f, rad,
                    new int[]{withAlpha(th.accent, 90), withAlpha(th.panelFill, 245)},
                    new float[]{0f, 1f}, Shader.TileMode.CLAMP));
        } else {
            fill.setColor(withAlpha(th.panelFill, 235));
        }
        c.drawCircle(r.centerX(), r.centerY(), rad, fill);
        fill.setShader(null);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(1.6f);
        stroke.setColor(withAlpha(th.accent, 210));
        c.drawCircle(r.centerX(), r.centerY(), rad - 1f, stroke);

        if (icon == 1) {
            drawPlay(c, r.centerX(), r.centerY(), rad * 0.55f, false, th.text);
        } else if (icon == 2) {
            drawPlay(c, r.centerX(), r.centerY(), rad * 0.6f, true, th.text);
        } else if (icon == 3) {
            drawPause(c, r.centerX(), r.centerY(), rad * 0.42f, th.text);
        } else {
            drawPlay(c, r.centerX(), r.centerY(), rad * 0.6f, true, th.text);
        }
    }

    private void drawSmallButton(Canvas c, RectF r, Theme th, boolean on, int kind, boolean playing) {
        int color = on ? th.accent : withAlpha(th.textDim, 190);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(1.2f);
        stroke.setColor(on ? withAlpha(th.accent, 200) : withAlpha(th.panelStroke, 150));
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(on ? withAlpha(th.accent, 40) : withAlpha(0xFFFFFF, 8));
        c.drawCircle(r.centerX(), r.centerY(), r.width() / 2f, fill);
        c.drawCircle(r.centerX(), r.centerY(), r.width() / 2f, stroke);
        if (kind == 0) {
            drawShuffle(c, r.centerX(), r.centerY(), r.width() * 0.28f, color);
        } else {
            drawRepeat(c, r.centerX(), r.centerY(), r.width() * 0.26f, color);
        }
    }

    private void drawCircleIcon(Canvas c, RectF r, Theme th, int kind) {
        float rad = r.width() / 2f;
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(withAlpha(0xFFFFFF, 12));
        c.drawCircle(r.centerX(), r.centerY(), rad, fill);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(1.3f);
        stroke.setColor(withAlpha(th.accent, 160));
        c.drawCircle(r.centerX(), r.centerY(), rad - 1f, stroke);
        if (kind == 0) {
            drawPlay(c, r.centerX(), r.centerY(), rad * 0.4f, false, th.text);
        } else if (kind == 2) {
            drawPlay(c, r.centerX(), r.centerY(), rad * 0.4f, true, th.text);
        }
    }

    // ------------------------------------------------------------------
    // Tocchi
    // ------------------------------------------------------------------

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float x = (e.getX() - offX) / scale;
        float y = (e.getY() - offY) / scale;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downTime = SystemClock.uptimeMillis();
                dragKind = DRAG_NONE;
                dragAccum = 0f;
                dragged = 0f;
                dragLast = y;
                if (page == PAGE_MUSIC && rSeek.contains(x, y)) {
                    dragKind = DRAG_SEEK;
                    seeking = true;
                    seekPreview = seekAt(x);
                } else if (rVol.contains(x, y)) {
                    dragKind = DRAG_VOLUME;
                    setVolumeFromX(x);
                } else if (page == PAGE_AUDIO && rAudioRow[7].contains(x, y)) {
                    dragKind = DRAG_SYSVOLUME;
                    setVolumeFromAudioX(x);
                } else if (page == PAGE_MUSIC && rPlayCard.contains(x, y)) {
                    dragKind = DRAG_PLAYLIST;
                } else if (page == PAGE_PHONE && rPhoneCard.contains(x, y)) {
                    dragKind = DRAG_CALLS;
                } else if (page == PAGE_BT && rDevCard.contains(x, y)) {
                    dragKind = DRAG_DEVICES;
                }
                invalidate();
                return true;
            case MotionEvent.ACTION_MOVE:
                if (dragKind == DRAG_SEEK) {
                    seekPreview = seekAt(x);
                    invalidate();
                } else if (dragKind == DRAG_VOLUME) {
                    setVolumeFromX(x);
                } else if (dragKind == DRAG_SYSVOLUME) {
                    setVolumeFromAudioX(x);
                } else if (dragKind == DRAG_PLAYLIST || dragKind == DRAG_CALLS
                        || dragKind == DRAG_DEVICES) {
                    float dy = dragLast - y;
                    dragLast = y;
                    dragged += Math.abs(dy);
                    dragAccum += dy;
                    int rows = (int) (dragAccum / 40f);
                    if (rows != 0) {
                        if (dragKind == DRAG_PLAYLIST) {
                            plOffset = clamp(plOffset - rows, 0,
                                    Math.max(0, tracks.size() - rPlRow.length));
                        } else if (dragKind == DRAG_CALLS) {
                            listOffset = clamp(listOffset - rows, 0,
                                    Math.max(0, listSize() - rListRow.length));
                        } else {
                            devOffset = clamp(devOffset - rows, 0,
                                    Math.max(0, bt.devices().size() - rDevRow.length));
                        }
                        dragAccum -= rows * 40f;
                    }
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_UP:
                if (dragKind == DRAG_SEEK && seeking) {
                    player.seekTo(seekPreview);
                    seeking = false;
                }
                if (dragged < 10f) {
                    tap(x, y, SystemClock.uptimeMillis() - downTime > 600L);
                }
                dragKind = DRAG_NONE;
                invalidate();
                return true;
            case MotionEvent.ACTION_CANCEL:
                dragKind = DRAG_NONE;
                seeking = false;
                return true;
            default:
                return super.onTouchEvent(e);
        }
    }

    private int seekAt(float x) {
        float k = (x - rSeek.left) / rSeek.width();
        k = Math.max(0f, Math.min(1f, k));
        return (int) (k * player.duration());
    }

    private void setVolumeFromX(float x) {
        float k = (x - rVol.left) / rVol.width();
        k = Math.max(0f, Math.min(1f, k));
        volume = Math.round(k * 100f);
        applyVolume();
        invalidate();
    }

    private void setVolumeFromAudioX(float x) {
        float k = (x - 480f) / 168f;
        k = Math.max(0f, Math.min(1f, k));
        volume = Math.round(k * 100f);
        applyVolume();
        invalidate();
    }

    private void applyVolume() {
        try {
            if (am == null) {
                return;
            }
            int max = Math.max(1, am.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
            int idx = Math.round(volume * max / 100f);
            am.setStreamVolume(AudioManager.STREAM_MUSIC, Math.max(0, Math.min(max, idx)), 0);
        } catch (Exception ignored) {
        }
    }

    public void nudgeVolume(int delta) {
        volume = clamp(volume + delta, 0, 100);
        applyVolume();
        invalidate();
    }

    private void tap(float x, float y, boolean longPress) {
        if (themePanel) {
            for (int i = 0; i < rThemeChip.length; i++) {
                if (rThemeChip[i].contains(x, y)) {
                    themeIndex = i;
                    buildPaints();
                    savePrefs();
                    themePanel = false;
                    invalidate();
                    return;
                }
            }
            if (rThemeClose.contains(x, y) || !rThemePanel.contains(x, y)) {
                themePanel = false;
                invalidate();
            }
            return;
        }
        if (rHeaderHome.contains(x, y)) {
            goLauncher();
            return;
        }
        if (rHeaderBack.contains(x, y)) {
            closeApp();
            return;
        }
        if (rHeaderPill.contains(x, y)) {
            openBtSettings();
            return;
        }
        if (rHeaderGear.contains(x, y)) {
            openBtSettings();
            return;
        }
        if (rHeaderTheme.contains(x, y)) {
            themePanel = true;
            invalidate();
            return;
        }
        for (int i = 0; i < rTab.length; i++) {
            if (rTab[i].contains(x, y)) {
                page = i;
                if (i == PAGE_PHONE && !callsLoaded) {
                    loadCalls();
                }
                invalidate();
                return;
            }
        }
        if (rMiniPlay.contains(x, y)) {
            togglePlay();
            return;
        }
        if (rMiniPrev.contains(x, y)) {
            prevTrack();
            return;
        }
        if (rMiniNext.contains(x, y)) {
            nextTrack();
            return;
        }
        if (page == PAGE_MUSIC) {
            if (tapMusic(x, y, longPress)) {
                return;
            }
        } else if (page == PAGE_PHONE) {
            if (tapPhone(x, y)) {
                return;
            }
        } else if (page == PAGE_BT) {
            if (tapBt(x, y, longPress)) {
                return;
            }
        } else if (tapAudio(x, y)) {
            return;
        }
    }

    private boolean tapMusic(float x, float y, boolean longPress) {
        if (rPlRefresh.contains(x, y)) {
            refreshLibrary();
            return true;
        }
        if (rMusicBtn[2].contains(x, y)) {
            togglePlay();
            return true;
        }
        if (rMusicBtn[1].contains(x, y)) {
            prevTrack();
            return true;
        }
        if (rMusicBtn[3].contains(x, y)) {
            nextTrack();
            return true;
        }
        if (rMusicBtn[0].contains(x, y)) {
            player.setShuffle(!player.shuffle());
            savePrefs();
            notice(player.shuffle() ? "Riproduzione casuale" : "Ordine della coda");
            return true;
        }
        if (rMusicBtn[4].contains(x, y)) {
            player.setRepeatAll(!player.repeatAll());
            savePrefs();
            notice(player.repeatAll() ? "Ripete tutta la coda" : "Si ferma alla fine");
            return true;
        }
        for (int i = 0; i < rPlRow.length; i++) {
            if (rPlRow[i].contains(x, y)) {
                int idx = plOffset + i;
                if (idx < tracks.size()) {
                    player.playAt(idx);
                }
                return true;
            }
        }
        return false;
    }

    private boolean tapPhone(float x, float y) {
        if (rTabRecent.contains(x, y)) {
            listMode = 0;
            listOffset = 0;
            invalidate();
            return true;
        }
        if (rTabContacts.contains(x, y)) {
            listMode = 1;
            listOffset = 0;
            if (contacts.isEmpty()) {
                loadCalls();
            }
            invalidate();
            return true;
        }
        if (rListRefresh.contains(x, y)) {
            callsLoaded = false;
            loadCalls();
            notice("Aggiorno chiamate e rubrica");
            return true;
        }
        if (rBackspace.contains(x, y)) {
            if (dial.length() > 0) {
                dial = dial.substring(0, dial.length() - 1);
            }
            invalidate();
            return true;
        }
        String[] keys = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "*", "0", "#"};
        for (int i = 0; i < rKey.length; i++) {
            if (rKey[i].contains(x, y)) {
                if (dial.length() < 20) {
                    dial = dial + keys[i];
                }
                invalidate();
                return true;
            }
        }
        if (rCallBtn.contains(x, y)) {
            if (dial.length() > 0) {
                dialNow(dial);
                dial = "";
                invalidate();
            } else {
                notice("Digita un numero");
            }
            return true;
        }
        List<Calls.Entry> items = list();
        for (int i = 0; i < rListRow.length; i++) {
            if (rListRow[i].contains(x, y)) {
                int idx = listOffset + i;
                if (idx < items.size()) {
                    dialNow(items.get(idx).number);
                }
                return true;
            }
        }
        return false;
    }

    private boolean tapBt(float x, float y, boolean longPress) {
        if (rBtBtn[0].contains(x, y)) {
            openBtSettings();
            return true;
        }
        if (rBtBtn[1].contains(x, y)) {
            if (bt.enabled()) {
                openBtSettings();
                notice("Disattiva il Bluetooth dalle impostazioni");
            } else {
                bt.enable();
                bt.maybeRefresh(0);
                notice(bt.enabled() ? "Bluetooth attivato" : "Attiva il Bluetooth dalle impostazioni");
            }
            return true;
        }
        if (rBtBtn[2].contains(x, y)) {
            showDiagnostics();
            return true;
        }
        for (int i = 0; i < rDevRow.length; i++) {
            if (rDevRow[i].contains(x, y)) {
                int idx = devOffset + i;
                BtLink.Dev d = bt.devAt(idx);
                if (d == null) {
                    return true;
                }
                if (d.connected()) {
                    bt.disconnect(idx);
                    notice(bt.note());
                } else if (!bt.connect(idx)) {
                    openBtSettings();
                } else {
                    notice(bt.note());
                }
                return true;
            }
        }
        return false;
    }

    private boolean tapAudio(float x, float y) {
        for (int i = 0; i < rAudioRow.length; i++) {
            if (!rAudioRow[i].contains(x, y)) {
                continue;
            }
            if (i == 0) {
                cycleOutput();
            } else if (i == 1) {
                callsBt = !callsBt;
                savePrefs();
                if (callsBt && !hasSco) {
                    notice("Canale Bluetooth per le chiamate non presente");
                } else {
                    notice(callsBt ? "Chiamate su Bluetooth" : "Chiamate su telefono");
                }
            } else if (i == 2) {
                player.setPauseForOthers(!player.pauseForOthers());
                savePrefs();
                notice(player.pauseForOthers() ? "Pausa con altri audio" : "Continua insieme agli altri");
            } else if (i == 3) {
                player.setDuckInsteadOfPause(!player.duckInsteadOfPause());
                savePrefs();
                notice(player.duckInsteadOfPause() ? "Abbassa il volume" : "Ferma la musica");
            } else if (i == 4) {
                player.setResumeAfterFocus(!player.resumeAfterFocus());
                savePrefs();
                notice(player.resumeAfterFocus() ? "Riprende dopo l'audio" : "Resta in pausa");
            } else if (i == 5) {
                spectrumOn = !spectrumOn;
                savePrefs();
            } else if (i == 6) {
                themePanel = true;
            }
            invalidate();
            return true;
        }
        if (rInfoBtn[0].contains(x, y)) {
            openBtSettings();
            return true;
        }
        if (rInfoBtn[1].contains(x, y)) {
            openAudioSettings();
            return true;
        }
        return false;
    }

    private void cycleOutput() {
        refreshOutputs();
        if (outputs.isEmpty()) {
            notice("Nessuna uscita audio rilevata");
            return;
        }
        if (outputs.size() == 1) {
            notice("Una sola uscita: " + outputs.get(0).name);
            return;
        }
        int cur = -1;
        for (int i = 0; i < outputs.size(); i++) {
            if (player.sink() != null && outputs.get(i).info.getId() == player.sink().getId()) {
                cur = i;
            }
        }
        AudioIo.Out next = outputs.get((cur + 1) % outputs.size());
        player.setSink(next.info);
        notice("Audio su " + next.name);
    }

    // ------------------------------------------------------------------
    // Comandi esterni (tasti e activity)
    // ------------------------------------------------------------------

    public boolean closeOverlay() {
        if (themePanel) {
            themePanel = false;
            invalidate();
            return true;
        }
        return false;
    }

    public void togglePlay() {
        player.toggle();
        invalidate();
    }

    public void playMusic() {
        player.play();
        invalidate();
    }

    public void pauseMusic() {
        player.pause();
        invalidate();
    }

    public void nextTrack() {
        player.next(true);
        invalidate();
    }

    public void prevTrack() {
        player.prev();
        invalidate();
    }

    private void goLauncher() {
        try {
            Intent i = new Intent(Intent.ACTION_MAIN);
            i.addCategory(Intent.CATEGORY_HOME);
            i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
        } catch (Exception ignored) {
        }
    }

    private void closeApp() {
        try {
            if (ctx instanceof MainActivity) {
                ((MainActivity) ctx).finish();
            }
        } catch (Exception ignored) {
        }
    }

    private void dialNow(String number) {
        if (callsBt) {
            if (!hasSco) {
                notice("Chiamata dall'autoradio: canale Bluetooth assente");
            } else if (!AudioIo.routeCallToBluetooth(ctx)) {
                notice("Canale Bluetooth delle chiamate non disponibile");
            }
        }
        if (ctx instanceof MainActivity) {
            ((MainActivity) ctx).dial(number);
        }
    }

    private void openBtSettings() {
        if (ctx instanceof MainActivity) {
            ((MainActivity) ctx).openBluetoothSettings();
        }
    }

    private void openAudioSettings() {
        if (ctx instanceof MainActivity) {
            ((MainActivity) ctx).openAudioSettings();
        }
    }

    private void showDiagnostics() {
        if (ctx instanceof MainActivity) {
            ((MainActivity) ctx).showDiagnostics(diagnosticsReport());
        }
    }

    public String diagnosticsReport() {
        StringBuilder sb = new StringBuilder();
        sb.append(bt.diagnostics());
        sb.append("\nFile audio: ").append(canReadAudio() ? "consentiti" : "negati");
        sb.append("\nContatti: ").append(canReadContacts() ? "consentiti" : "negati");
        sb.append("\nRegistro chiamate: ").append(canReadCallLog() ? "consentito" : "negato");
        sb.append("\nBrani nella libreria: ").append(tracks.size());
        sb.append("\nUscite audio: ").append(outputs.size());
        for (AudioIo.Out o : outputs) {
            sb.append("\n  - ").append(o.name).append(o.bluetooth ? " (bluetooth)" : "")
                    .append(", id ").append(o.info.getId());
        }
        sb.append("\nUscita Bluetooth: ").append(btOutput() != null ? "presente" : "assente");
        sb.append("\nCanale chiamate Bluetooth: ").append(hasSco ? "presente" : "assente");
        sb.append("\nUscita scelta: ")
                .append(player.sink() != null ? labelOfSink() : "automatica");
        return sb.toString();
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }
}
