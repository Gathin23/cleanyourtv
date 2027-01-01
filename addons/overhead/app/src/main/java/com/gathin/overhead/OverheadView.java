package com.gathin.overhead;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.os.SystemClock;
import android.view.Choreographer;
import android.view.View;

import java.text.DecimalFormatSymbols;
import java.util.Calendar;
import java.util.List;

/**
 * The screensaver's picture, a port of the mockup's draw(): the map bitmap, the style's extras (radar rings and
 * sweep, compass, aurora, scanlines), the centre, ground traffic, trails, planes with their labels, and the HUD
 * (clock, plane count, the card about one plane, the attribution). Everything is laid out for 1080 lines and
 * scaled by the real height.
 *
 * <p>Burn-in: the whole scene drifts on a +-16 px Lissajous path (23 and 31 min); the HUD changes corners every
 * 10 min with a 3 s fade and drifts +-10 px on its own.
 *
 * <p>Runs only while attached and visible: Choreographer at about 30 fps, no allocations per frame (the paints,
 * shaders, buffers and text are reused), and the network ({@link Session}) only in that time.
 */
final class OverheadView extends View implements Choreographer.FrameCallback, Session.Listener {
    private static final double ORBIT_A = 16, ORBIT_PX = 23 * 60, ORBIT_PY = 31 * 60;
    private static final double HUD_SLOT = 600, HUD_FADE = 3, HUD_A = 10;
    private static final long FRAME_NS = 25_000_000L;   // every other vsync at 60 Hz: about 30 fps
    private static final double KT_KMH = 1.852, FT_M = 0.3048;
    private static final String ATTRIBUTION = "adsb.fi · © OpenMapTiles · © OpenStreetMap";
    private static final int[] RING_KM = {1, 2, 5, 10, 20, 50};
    private static final int CHUNK = 12;
    /** A longer trail is drawn in about this many chunks, so its draw calls stay near the short trail's 15. */
    private static final int LONG_CHUNKS = 24;
    /** A helicopter's size, screen px per icon px at 1080 lines: larger than a plane's 1.55, as its body is slim. */
    private static final float HELI_K = 1.9f;
    /** Its rotor: blade length in icon px, and degrees a second, slow enough to be seen turning. */
    private static final float ROTOR_R = 12.5f;
    private static final double ROTOR_DEG_S = 200;
    /** The aurora's three veils: height in the 1080 frame and phase. */
    private static final float[] AURORA_Y = {260, 420, 160};
    private static final double[] AURORA_PHASE = {0, 2.1, 4.2};
    private static final String[] NAME_TAILS = {" International Airport", " Nemzetközi Airport", " Airport",
        " International"};

    private Config config;
    private Styles.Style style;
    private boolean attached, visible;
    private Session session;
    private TvLocation lookup;
    private Frame home;
    private Bitmap mapBitmap;
    /** busy_places (null when off): which map to show, and the next one while it loads out of sight. */
    private Roamer roamer;
    private Session incoming;
    private int incomingPlace;
    private Bitmap incomingBitmap;
    private double incomingAt;
    /** A map that is not in after this long is given up for now. */
    private static final double INCOMING_S = 90;
    private long lastFrameNs;
    private double sweepA;
    private String featured;
    /** When the route lookups for the planes on screen were last started (render thread). */
    private double prefetchedAt = -1e9;
    private Route route;
    /** The featured plane's airline ("" unknown) and its own landing or take-off here (null none); render thread. */
    private String airline = "";
    private RunwayUse.Sign localSign;
    private String routeFor;
    private double routeCheckedAt = -1e9;

    // Paints and shapes, made once.
    private final Paint bmpPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Paint shade = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint screen = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path plane = Shapes.plane(), tri = Shapes.tri(), heli = Shapes.heli();
    private final Matrix matrix = new Matrix();
    private final RectF rect = new RectF();
    private final Calendar calendar = Calendar.getInstance();

    // Made per size and style.
    private int sizeW, sizeH;
    private float u;   // screen px per mockup px: height / 1080
    private SweepGradient sweepShader;
    private RadialGradient vignette;
    private BitmapShader scanShader;
    private final RadialGradient[] auroraShaders = new RadialGradient[3];
    private float[] compassTicks;
    private final CharBuf[] ringText = new CharBuf[5];
    private int ringKm;

    // Text, reused.
    private final char group, decimal;
    private final CharBuf clock = new CharBuf(), count = new CharBuf(), status = new CharBuf();
    private final CharBuf cardTitle = new CharBuf(), cardLine1 = new CharBuf(), cardRoute = new CharBuf();
    private final CharBuf cardAirline = new CharBuf();
    private final CharBuf cardLine3 = new CharBuf(), attribution = new CharBuf().append(ATTRIBUTION);
    private final CharBuf compassText = new CharBuf();
    /** The runway line under the plane count, rebuilt when its designators or its age in minutes change. */
    private final CharBuf runwayLine = new CharBuf();
    private RunwayUse runwayFor;
    private int runwayVersion = -1, runwayAgo = -1;
    private boolean runwayShown;
    private float runwayW;
    private final String rwLanding, rwTakingOff, rwRunway;
    private final String[] rwAgo;
    private long clockMinute = -1;
    private int countValue = -1;
    private final String levelText, fpm, ms;
    private final String[] loadingMap, mapFailed, noData, inSeconds, inMinutes;
    private final String waiting;

    // Plane labels, per index of the track list.
    private CharBuf[] labT1 = new CharBuf[0], labT2 = new CharBuf[0];
    private float[] labX = new float[0], labY0 = new float[0], labW = new float[0];
    private boolean[] labRight = new boolean[0];
    private float[] boxes = new float[0];
    private int boxCount;
    private final float[] hudBoxes = new float[12];
    private float[] lines = new float[4 * 2 * CHUNK + 8];

    // HUD layout this frame.
    private int cardCorner, clockCorner, attrCorner;
    /** The centre mark and compass are drawn only when an airport is this close to the centre. */
    private static final double CENTRE_AIRPORT_M = 3000;
    private MapData centreFor;
    private boolean centreAirport;
    private float hudA, hudDx, hudDy;
    private Track cardTrack;
    private boolean cardRouteShown;
    /** The card's width this frame, in screen px: its widest line plus the padding, within 300 and 520 card px. */
    private float cardW;

    OverheadView(Context context, Config config) {
        super(context);
        this.config = config;
        this.style = Styles.get(config.style);
        setFocusable(false);
        DecimalFormatSymbols symbols = DecimalFormatSymbols.getInstance();
        group = symbols.getGroupingSeparator();
        decimal = symbols.getDecimalSeparator();
        levelText = context.getString(R.string.level);
        fpm = context.getString(R.string.unit_fpm);
        ms = context.getString(R.string.unit_ms);
        waiting = context.getString(R.string.waiting_data);
        loadingMap = template(context, R.string.loading_map);
        mapFailed = template(context, R.string.map_failed);
        noData = template(context, R.string.no_data);
        inSeconds = template(context, R.string.in_seconds);
        inMinutes = template(context, R.string.in_minutes);
        rwLanding = context.getString(R.string.runway_landing);
        rwTakingOff = context.getString(R.string.runway_taking_off);
        rwRunway = context.getString(R.string.runway_both);
        rwAgo = template(context, R.string.runway_ago);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        halo.setStyle(Paint.Style.STROKE);
        halo.setStrokeJoin(Paint.Join.ROUND);
        screen.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SCREEN));
        for (int i = 0; i < ringText.length; i++) ringText[i] = new CharBuf();
    }

    /** A resource string with one %1$s, split round it, so filling it in allocates nothing. */
    private static String[] template(Context context, int id) {
        String s = context.getString(id, "\u0001");
        int at = s.indexOf('\u0001');
        return at < 0 ? new String[] {s, ""} : new String[] {s.substring(0, at), s.substring(at + 1)};
    }

    /** A new style (Left and Right on the card): the map is drawn again in it, the rest from the next frame. */
    void setStyle(String id) {
        config.style = id;
        style = Styles.get(id);
        styleShaders();
        if (session != null) session.requestPaint(style);
        if (incoming != null) {
            incomingBitmap = null;
            incoming.requestPaint(style);
        }
        invalidate();
    }

    // ---------- lifecycle ----------

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        attached = true;
        visible = getWindowVisibility() == VISIBLE;
        update();
    }

    @Override
    protected void onDetachedFromWindow() {
        attached = false;
        update();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        visible = visibility == VISIBLE;
        update();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w != sizeW || h != sizeH) {
            stopSession();
            sizeW = w;
            sizeH = h;
            if (w > 0 && h > 0) sizeShaders();
        }
        update();
    }

    /** Starts or stops the session and the frame loop to match whether we are on screen. */
    private void update() {
        boolean on = attached && visible && sizeW > 0 && sizeH > 0;
        if (!on) {
            stopSession();
        } else if (session == null && lookup == null) {
            if (config.autoLocation && TvLocation.permitted(getContext())) {
                lookup = new TvLocation(getContext(), this::startSession);
                lookup.start();
            } else {
                startSession(null);
            }
        }
    }

    private void startSession(double[] centre) {
        lookup = null;
        double lat = centre == null ? config.lat : centre[0];
        double lon = centre == null ? config.lon : centre[1];
        home = new Frame(lat, lon, config.radiusKm, sizeW, sizeH);
        session = newSession(Roamer.HOME);
        session.start(style, false);
        showFrame(session.frame);
        roamer = config.busyPlacesOn()
                ? new Roamer(Places.AT.length, (int) (burnClock() / Roamer.VISIT_S)) : null;
        lastFrameNs = 0;
        Choreographer.getInstance().postFrameCallback(this);
    }

    private void stopSession() {
        if (lookup != null) lookup.cancel();
        lookup = null;
        home = null;
        Choreographer.getInstance().removeFrameCallback(this);
        if (session != null) session.stop();
        session = null;
        dropIncoming();
        mapBitmap = null;   // the GC frees it; the next start paints a new one
        forgetFeatured();
    }

    private void forgetFeatured() {
        featured = null;
        route = null;
        airline = "";
        localSign = null;
        routeFor = null;
    }

    /** The session for the chosen centre or a busy place; the runway line belongs to the centre only. */
    private Session newSession(int place) {
        if (place == Roamer.HOME) {
            return new Session(getContext(), home, config.trail,
                    config.runwayInfoOn() ? config.runwayAirport : null, this, null);
        }
        Frame frame = new Frame(Places.AT[place][0], Places.AT[place][1], Places.RADIUS_KM, sizeW, sizeH);
        return new Session(getContext(), frame, config.trail, null, this, home);
    }

    private void showFrame(Frame frame) {
        ringKm = ringKm(frame);
        for (int i = 0; i < 5; i++) ringText[i].clear().append((long) (i + 1) * ringKm, (char) 0).append(" km");
        countValue = -1;   // the line also names the place
    }

    /** Loads the next map behind the one on screen, and swaps once it and its aircraft are in. */
    private void roam(double dt, double mono) {
        Session s = session;
        int planes = 0;
        for (Track t : s.traffic.tracks()) {
            if (!t.gone && t.x >= 0 && t.x <= sizeW && t.y >= 0 && t.y <= sizeH) planes++;
        }
        int want = roamer.step(mono, planes, s.polled && s.pollOk, s.homeBusy);
        if (incoming != null) {
            boolean notNeeded = roamer.shown() == Roamer.HOME && planes > 0;
            boolean homeInstead = want == Roamer.HOME && incomingPlace != Roamer.HOME;
            if (notNeeded || homeInstead) dropIncoming();
        }
        if (incoming == null && want != Roamer.STAY) {
            incomingPlace = want;
            incomingAt = mono;
            incoming = newSession(want);
            incoming.start(style, true);
        }
        if (incoming == null) return;
        incoming.traffic.update(dt, mono);
        if (incomingBitmap != null && incoming.pollOk) {
            s.stop();
            session = incoming;
            mapBitmap = incomingBitmap;
            incoming = null;
            incomingBitmap = null;
            forgetFeatured();
            roamer.arrived(incomingPlace, mono);
            showFrame(session.frame);
        } else if (mono - incomingAt > INCOMING_S) {
            roamer.skip(incomingPlace);
            dropIncoming();
        }
    }

    private void dropIncoming() {
        if (incoming != null) incoming.stop();
        incoming = null;
        incomingBitmap = null;
    }

    @Override
    public void onMapBitmap(Session from, Bitmap bitmap, Styles.Style painted, boolean withMap) {
        if (from == incoming) {
            if (withMap && painted == style) incomingBitmap = bitmap;
            return;
        }
        if (from != session) return;
        // Keep an older bitmap of the right style rather than show one of the wrong style... unless there is none.
        if (painted == style || mapBitmap == null) mapBitmap = bitmap;
        invalidate();
    }

    @Override
    public void doFrame(long frameTimeNanos) {
        Session s = session;
        if (s == null) return;
        Choreographer.getInstance().postFrameCallback(this);
        if (lastFrameNs != 0 && frameTimeNanos - lastFrameNs < FRAME_NS) return;
        double dt = lastFrameNs == 0 ? 0 : Math.min(.1, (frameTimeNanos - lastFrameNs) / 1e9);
        lastFrameNs = frameTimeNanos;
        double mono = SystemClock.elapsedRealtime() / 1000.0;
        s.traffic.update(dt, mono);
        if (roamer != null) {
            roam(dt, mono);
            s = session;
        }
        sweepA = (sweepA + dt * 60) % 360;
        if (mono - prefetchedAt >= 1) {
            prefetchedAt = mono;
            s.prefetchRoutes();
        }
        featured = s.traffic.featured(mono);
        Track f = s.traffic.track(featured);
        if (f == null) {
            route = null;
            airline = "";
            localSign = null;
            routeFor = null;
        } else if (!f.callsign.equals(routeFor) || mono - routeCheckedAt >= 1) {
            // Routes.peek is cheap but not free: once a second, and at once for a new plane.
            routeFor = f.callsign;
            routeCheckedAt = mono;
            Frame fr = s.frame;
            double mx = fr.cx + (f.x - fr.w / 2.0) / fr.world, my = fr.cy + (f.y - fr.h / 2.0) / fr.world;
            double lon = mx * 360 - 180;
            double lat = Math.toDegrees(Math.atan(Math.sinh(Math.PI * (1 - 2 * my))));
            route = s.route(f.callsign, f.hex, lat, lon, f.trk, mono);
            airline = s.airline(f.callsign);
            RunwayUse rw = s.traffic.runways();
            localSign = rw == null ? null : rw.sign(f.hex, mono);
        }
        invalidate();
    }

    // ---------- shaders per size and style ----------

    private void sizeShaders() {
        u = sizeH / 1080f;
        float cx = sizeW / 2f, cy = sizeH / 2f;
        float r0 = sizeH * .45f, r1 = sizeW * .65f;
        vignette = new RadialGradient(cx, cy, r1, new int[] {0, 0, 0x8C000000},
                new float[] {0, r0 / r1, 1}, Shader.TileMode.CLAMP);
        Bitmap scan = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888);
        int line = 0x59000000;
        for (int x = 0; x < 4; x++) {
            scan.setPixel(x, 0, line);
            scan.setPixel(x, 2, line);
        }
        scanShader = new BitmapShader(scan, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
        int[] rgb = {0x6AF3C9, 0x8FA8FF, 0xD79BFF};
        for (int i = 0; i < 3; i++) {
            auroraShaders[i] = new RadialGradient(0, 0, 700 * u, new int[] {(26 << 24) | rgb[i], rgb[i]},
                    null, Shader.TileMode.CLAMP);
        }
        float r = 210 * u;
        compassTicks = new float[72 * 4];
        for (int d = 0, i = 0; d < 360; d += 5) {
            double a = Math.toRadians(d);
            float l = (d % 30 != 0 ? 7 : 16) * u;
            compassTicks[i++] = (float) (cx + r * Math.sin(a));
            compassTicks[i++] = (float) (cy - r * Math.cos(a));
            compassTicks[i++] = (float) (cx + (r - l) * Math.sin(a));
            compassTicks[i++] = (float) (cy - (r - l) * Math.cos(a));
        }
        styleShaders();
    }

    private void styleShaders() {
        if (sizeW == 0) return;
        // The sweep: the mockup's 30 wedges fading over 0.75 rad behind the beam, as one gradient.
        int c = style.sweep & 0xFFFFFF;
        float tail = (float) (1 - 0.75 / (2 * Math.PI));
        sweepShader = new SweepGradient(sizeW / 2f, sizeH / 2f, new int[] {c, c, (56 << 24) | c},
                new float[] {0, tail, 1});
    }

    static int ringKm(Frame f) {
        double half = f.w / 2.0 * f.mpp / 1000;
        for (int km : RING_KM) if (half / km <= 5) return km;
        return 50;
    }

    // ---------- burn-in ----------

    /** Seconds since boot: the drift and the corner rotation carry on from one start to the next. */
    private static double burnClock() {
        return SystemClock.elapsedRealtime() / 1000.0;
    }

    private void hudLayout(double bt) {
        long slot = (long) Math.floor(bt / HUD_SLOT);
        double into = bt - slot * HUD_SLOT;
        int[] corners = Config.hudCorners(config.hud, slot);
        cardCorner = corners[0];
        clockCorner = corners[1];
        attrCorner = corners[2];
        hudA = (float) (into < HUD_FADE ? into / HUD_FADE : (HUD_SLOT - into < HUD_FADE ? (HUD_SLOT - into) / HUD_FADE : 1));
        hudDx = (float) (HUD_A * u * Math.sin(2 * Math.PI * bt / 470));
        hudDy = (float) (HUD_A * u * Math.cos(2 * Math.PI * bt / 610));
    }

    /** Corners: 0 top-left, 1 top-right, 2 bottom-right, 3 bottom-left. */
    private float cornerX(int c, float w, float pad) {
        return c == 0 || c == 3 ? pad : sizeW - pad - w;
    }

    private float cornerY(int c, float h, float pad) {
        return c < 2 ? pad : sizeH - pad - h;
    }

    // ---------- drawing ----------

    @Override
    protected void onDraw(Canvas canvas) {
        Styles.Style s = style;
        canvas.drawColor(s.bg);
        Session ses = session;
        if (ses == null || sizeW == 0) return;
        double mono = SystemClock.elapsedRealtime() / 1000.0, bt = burnClock();
        float ox = (float) (ORBIT_A * u * Math.sin(2 * Math.PI * bt / ORBIT_PX));
        float oy = (float) (ORBIT_A * u * Math.sin(2 * Math.PI * bt / ORBIT_PY + 1.1));
        if (mapBitmap != null) canvas.drawBitmap(mapBitmap, ox - MapPainter.M, oy - MapPainter.M, bmpPaint);

        List<Track> list = ses.traffic.tracks();
        hudLayout(bt);
        prepareHud(ses, list, ox, oy);

        canvas.save();
        canvas.translate(ox, oy);
        if (s.aurora) drawAurora(canvas, mono);
        if (s.rings) drawRings(canvas, ses.frame);
        MapData md = ses.map;
        if (md != centreFor) {
            centreFor = md;
            centreAirport = md != null && MapData.airportNear(md.labels, sizeW / 2f, sizeH / 2f,
                    (float) (CENTRE_AIRPORT_M / ses.frame.mpp));
        }
        if ("on".equals(config.centreMark) || (centreAirport && !"off".equals(config.centreMark))) {
            if (s.compass) drawCompass(canvas);
            drawCentre(canvas, s, mono);
        }
        drawGround(canvas, s, ses);
        int n = list.size();
        for (int i = 0; i < n; i++) drawTrail(canvas, s, list.get(i), mono);
        placeLabels(list);
        for (int i = 0; i < n; i++) drawPlane(canvas, s, list.get(i), i, mono);
        canvas.restore();
        if (s.scan) drawScan(canvas, oy);
        drawHud(canvas, s);
    }

    private void drawAurora(Canvas c, double t) {
        for (int i = 0; i < 3; i++) {
            float y = (float) ((AURORA_Y[i] + 60 * Math.sin(t / 47 + AURORA_PHASE[i])) * u);
            float x = (float) (sizeW / 2f + 500 * u * Math.sin(t / 83 + AURORA_PHASE[i]));
            matrix.setTranslate(x, y);
            auroraShaders[i].setLocalMatrix(matrix);
            screen.setShader(auroraShaders[i]);
            c.drawCircle(x, y, 700 * u, screen);
        }
        screen.setShader(null);
    }

    private void drawRings(Canvas c, Frame f) {
        Styles.Style s = style;
        float cx = sizeW / 2f, cy = sizeH / 2f;
        float step = (float) (ringKm * 1000 / f.mpp);
        stroke.setColor(s.ring);
        stroke.setStrokeWidth(1.4f * u);
        text.setColor(s.ring);
        text.setTypeface(s.regular);
        text.setTextSize(14 * u);
        text.setTextAlign(Paint.Align.LEFT);
        for (int i = 1; i <= 5; i++) {
            c.drawCircle(cx, cy, i * step, stroke);
            CharBuf t = ringText[i - 1];
            c.drawText(t.chars, 0, t.len, cx + i * step * .707f + 6 * u, cy - i * step * .707f - 6 * u, text);
        }
        stroke.setStrokeWidth(.8f * u);
        c.drawLine(cx, cy - 6 * step, cx, cy + 6 * step, stroke);
        c.drawLine(cx - 9 * step, cy, cx + 9 * step, cy, stroke);
        // The sweep turns 60 deg/s; the beam is its leading edge.
        float deg = (float) (sweepA - 90);
        matrix.setRotate(deg, cx, cy);
        sweepShader.setLocalMatrix(matrix);
        shade.setShader(sweepShader);
        c.drawCircle(cx, cy, 1150 * u, shade);
        shade.setShader(null);
        double r0 = Math.toRadians(deg);
        stroke.setColor(Styles.alpha(s.sweep, .7f));
        stroke.setStrokeWidth(2 * u);
        c.drawLine(cx, cy, (float) (cx + 1150 * u * Math.cos(r0)), (float) (cy + 1150 * u * Math.sin(r0)), stroke);
    }

    private void drawCompass(Canvas c) {
        float cx = sizeW / 2f, cy = sizeH / 2f, r = 210 * u;
        stroke.setColor(0x73A9C8F0);
        stroke.setStrokeWidth(1.2f * u);
        c.drawCircle(cx, cy, r, stroke);
        c.drawLines(compassTicks, stroke);
        text.setColor(0xB3A9C8F0);
        text.setTypeface(style.bold);
        text.setTextSize(16 * u);
        text.setTextAlign(Paint.Align.CENTER);
        float rr = r + 18 * u;
        compassText.clear().append('N');
        c.drawText(compassText.chars, 0, 1, cx, cy - rr + 6 * u, text);
        compassText.clear().append('E');
        c.drawText(compassText.chars, 0, 1, cx + rr, cy + 6 * u, text);
        compassText.clear().append('S');
        c.drawText(compassText.chars, 0, 1, cx, cy + rr + 6 * u, text);
        compassText.clear().append('W');
        c.drawText(compassText.chars, 0, 1, cx - rr, cy + 6 * u, text);
        text.setTextAlign(Paint.Align.LEFT);
    }

    private void drawCentre(Canvas c, Styles.Style s, double t) {
        float cx = sizeW / 2f, cy = sizeH / 2f;
        stroke.setColor(Styles.alpha(s.hud, .9f));
        stroke.setStrokeWidth(2.5f * u);
        c.drawCircle(cx, cy, 9 * u, stroke);
        fill.setColor(Styles.alpha(s.hud, .9f));
        c.drawCircle(cx, cy, 3 * u, fill);
        float p = (float) ((t % 3) / 3);
        stroke.setColor(Styles.alpha(s.hud, .6f * (1 - p)));
        stroke.setStrokeWidth(2 * u);
        c.drawCircle(cx, cy, (9 + 30 * p) * u, stroke);
    }

    private void drawGround(Canvas c, Styles.Style s, Session ses) {
        List<Sample> ground = ses.traffic.ground();
        fill.setColor(Styles.alpha(s.label, s.light ? .35f : .45f));
        for (int i = 0, n = ground.size(); i < n; i++) {
            Sample g = ground.get(i);
            if (g.x < -20 * u || g.x > sizeW + 20 * u || g.y < -20 * u || g.y > sizeH + 20 * u) continue;
            c.drawCircle(g.x, g.y, 2.2f * u, fill);
        }
    }

    /**
     * The trail in chunks of 12 points (the short trail) or of 1/24 of a longer one, fading towards the tail as
     * {@link Trail#fade} says. Lines (drawLines) rather than paths, so nothing is rasterised again every frame; the
     * light style's dotted trail is dots every 8 px; the glow is a wide faint line under the line, which also works
     * where API 26 can't blur paths.
     */
    private void drawTrail(Canvas c, Styles.Style s, Track tr, double mono) {
        Trail trail = tr.trail;
        int n = trail.len + 1;
        if (n < 2) return;
        int col = s.altColour(tr.alt);
        float lw = (s.wideTrail ? 3 : 2) * u;
        int chunk = trail.kind == Trail.SHORT ? CHUNK : Math.max(CHUNK, (n + LONG_CHUNKS - 1) / LONG_CHUNKS);
        float head = trail.headAux(tr.x, tr.y, mono);
        for (int i = 0; i < n - 1; i += chunk) {
            int end = Math.min(n - 1, i + chunk);
            float a = (float) (tr.alpha * (s.light ? .45 : .6) * trail.fade(i, end, n, chunk, head));
            int count = 0;
            if (s.light) {
                // dash [2, 6] with round caps: a dot every 8 px, the first 1 px in
                float along = 1 * u, gap = 8 * u;
                for (int j = i; j < end; j++) {
                    float x0 = px(tr, j), y0 = py(tr, j), x1 = px(tr, j + 1), y1 = py(tr, j + 1);
                    float len = (float) Math.hypot(x1 - x0, y1 - y0);
                    while (along <= len) {
                        float f = along / len;
                        count = room(count, 2);
                        lines[count++] = x0 + (x1 - x0) * f;
                        lines[count++] = y0 + (y1 - y0) * f;
                        along += gap;
                    }
                    along -= len;
                }
                stroke.setColor(Styles.alpha(col, a));
                stroke.setStrokeWidth(lw);
                c.drawPoints(lines, 0, count, stroke);
                continue;
            }
            for (int j = i; j < end; j++) {
                count = room(count, 4);
                lines[count++] = px(tr, j);
                lines[count++] = py(tr, j);
                lines[count++] = px(tr, j + 1);
                lines[count++] = py(tr, j + 1);
            }
            if (s.glow > 0) {
                stroke.setColor(Styles.alpha(col, a * .22f));
                stroke.setStrokeWidth(lw + s.glow * .6f * u);
                c.drawLines(lines, 0, count, stroke);
            }
            stroke.setColor(Styles.alpha(col, a));
            stroke.setStrokeWidth(lw);
            c.drawLines(lines, 0, count, stroke);
        }
    }

    /** Point j of the trail with the current position as its last point. */
    private static float px(Track tr, int j) {
        return j < tr.trail.len ? tr.trail.xy[2 * j] : tr.x;
    }

    private static float py(Track tr, int j) {
        return j < tr.trail.len ? tr.trail.xy[2 * j + 1] : tr.y;
    }

    private int room(int count, int more) {
        if (count + more > lines.length) {
            float[] bigger = new float[lines.length * 2];
            System.arraycopy(lines, 0, bigger, 0, count);
            lines = bigger;
        }
        return count;
    }

    private void drawPlane(Canvas c, Styles.Style s, Track tr, int i, double t) {
        float x = tr.x, y = tr.y;
        int col = s.altColour(tr.alt);
        float a = tr.alpha;
        if (s.rings) {
            // phosphor: brightest right after the sweep passes
            double ang = (Math.toDegrees(Math.atan2(y - sizeH / 2f, x - sizeW / 2f)) + 450) % 360;
            double since = ((sweepA - ang) % 360 + 360) % 360;
            a *= (float) (.55 + .45 * Math.exp(-since / 90));
        }
        c.save();
        c.translate(x, y);
        float glow = s.glow * u;
        if (s.icon == Styles.ICON_BLIP) {
            if (glow > 0) {
                fill.setColor(Styles.alpha(col, a * .25f));
                c.drawCircle(0, 0, 6 * u + glow * .5f, fill);
            }
            fill.setColor(Styles.alpha(col, a));
            c.drawCircle(0, 0, 6 * u, fill);
            c.rotate((float) tr.trk);
            stroke.setColor(Styles.alpha(col, a));
            stroke.setStrokeWidth(2 * u);
            c.drawLine(0, 0, 0, -24 * u, stroke);
            if (tr.heli) {
                c.scale(1.6f * u, 1.6f * u);
                drawRotor(c, s, col, a, t, 1.2f, false);
            }
        } else if (s.icon == Styles.ICON_TRI) {
            c.rotate((float) tr.trk);
            float k = tr.heli ? HELI_K : 1;
            Path shape = tr.heli ? heli : tri;
            c.scale(k * u, k * u);
            if (glow > 0) {
                stroke.setColor(Styles.alpha(col, a * .25f));
                stroke.setStrokeWidth((2.2f + s.glow * .5f) / k);
                c.drawPath(shape, stroke);
            }
            stroke.setColor(Styles.alpha(col, a));
            stroke.setStrokeWidth(2.2f / k);
            c.drawPath(shape, stroke);
            if (tr.heli) drawRotor(c, s, col, a, t, 1.1f, false);
        } else {
            Path shape = tr.heli ? heli : plane;
            c.rotate((float) tr.trk);
            float k = tr.heli ? HELI_K : 1.55f;
            c.scale(k * u, k * u);
            if (glow > 0) {
                stroke.setColor(Styles.alpha(col, a * .22f));
                stroke.setStrokeWidth(s.glow * .45f);
                c.drawPath(shape, stroke);
            }
            fill.setColor(Styles.alpha(col, a));
            c.drawPath(shape, fill);
            if (tr.heli) drawRotor(c, s, col, a, t, 1.3f, true);
        }
        c.restore();

        // label: a halo in the background colour so map text never runs through it
        if (i < labT1.length) {
            float k = labelK(s), lu = labelU();
            float lx = labX[i];
            text.setTextAlign(labRight[i] ? Paint.Align.LEFT : Paint.Align.RIGHT);
            halo.setTextAlign(text.getTextAlign());
            halo.setColor(Styles.alpha(s.halo, tr.alpha));
            halo.setStrokeWidth(6 * lu);
            text.setColor(Styles.alpha(s.planeLabel(), tr.alpha));
            text.setTypeface(s.bold);
            halo.setTypeface(s.bold);
            text.setTextSize(19 * k);
            halo.setTextSize(19 * k);
            CharBuf t1 = labT1[i], t2 = labT2[i];
            float y1 = labY0[i] + 18 * k, y2 = labY0[i] + 36 * k;
            // A soft plate in the background colour: trails and map lines would otherwise show between the letters.
            float lx0 = labRight[i] ? lx : lx - labW[i];
            rect.set(lx0 - 6 * lu, labY0[i] - 1 * lu, lx0 + labW[i] + 6 * lu, labY0[i] + 42 * k);
            fill.setColor(Styles.alpha(s.halo, tr.alpha * .62f));
            c.drawRoundRect(rect, 6 * lu, 6 * lu, fill);
            c.drawText(t1.chars, 0, t1.len, lx, y1, halo);
            c.drawText(t1.chars, 0, t1.len, lx, y1, text);
            text.setTypeface(s.regular);
            halo.setTypeface(s.regular);
            text.setTextSize(14.5f * k);
            halo.setTextSize(14.5f * k);
            text.setColor(Styles.alpha(s.planeLabel(), tr.alpha * .85f));
            halo.setColor(Styles.alpha(s.halo, tr.alpha * .85f));
            c.drawText(t2.chars, 0, t2.len, lx, y2, halo);
            c.drawText(t2.chars, 0, t2.len, lx, y2, text);
            text.setTextAlign(Paint.Align.LEFT);
        }
        if (tr.hex.equals(featured)) {
            stroke.setColor(Styles.alpha(s.hud, (float) (tr.alpha * (.5 + .3 * Math.sin(t * 3)))));
            stroke.setStrokeWidth(2 * u);
            c.drawCircle(x, y, 26 * u, stroke);
        }
    }

    /**
     * Four turning blades about the origin, over a faint disc, in icon px (the canvas is already scaled). With an edge
     * they get an outline in the background colour, so they stay readable across the filled cabin.
     */
    private void drawRotor(Canvas c, Styles.Style s, int col, float a, double t, float width, boolean edge) {
        fill.setColor(Styles.alpha(col, a * .1f));
        c.drawCircle(0, 0, ROTOR_R, fill);
        c.save();
        c.rotate((float) (t * ROTOR_DEG_S % 360));
        if (edge) {
            stroke.setColor(Styles.alpha(s.halo, a * .8f));
            stroke.setStrokeWidth(width + .9f);
            c.drawLine(-ROTOR_R, 0, ROTOR_R, 0, stroke);
            c.drawLine(0, -ROTOR_R, 0, ROTOR_R, stroke);
        }
        stroke.setColor(Styles.alpha(col, a));
        stroke.setStrokeWidth(width);
        c.drawLine(-ROTOR_R, 0, ROTOR_R, 0, stroke);
        c.drawLine(0, -ROTOR_R, 0, ROTOR_R, stroke);
        c.restore();
    }

    // ---------- plane labels ----------

    private void ensureLabels(int n) {
        // The boxes also hold the three HUD boxes, so they are needed with no planes at all (the first frames).
        if (labT1.length >= n && boxes.length >= 4 * (2 * n + 3)) return;
        int m = Math.max(n, labT1.length * 2 + 8);
        CharBuf[] t1 = new CharBuf[m], t2 = new CharBuf[m];
        for (int i = 0; i < m; i++) {
            t1[i] = i < labT1.length ? labT1[i] : new CharBuf();
            t2[i] = i < labT2.length ? labT2[i] : new CharBuf();
        }
        labT1 = t1;
        labT2 = t2;
        labX = new float[m];
        labW = new float[m];
        labY0 = new float[m];
        labRight = new boolean[m];
        boxes = new float[4 * (2 * m + 3)];
    }

    private boolean hit(float x0, float y0, float x1, float y1) {
        for (int i = 0; i < boxCount; i++) {
            int b = 4 * i;
            if (x0 < boxes[b + 2] && x1 > boxes[b] && y0 < boxes[b + 3] && y1 > boxes[b + 1]) return true;
        }
        return false;
    }

    private void addBox(float x0, float y0, float x1, float y1) {
        int b = 4 * boxCount++;
        boxes[b] = x0;
        boxes[b + 1] = y0;
        boxes[b + 2] = x1;
        boxes[b + 3] = y1;
    }

    /**
     * The mockup's placeLabels: each label tries right-above, right-below, left-above, left-below of its plane
     * (its last corner first) and takes the first that overlaps no other label, no plane and no HUD box; with no
     * free spot it keeps its corner. The featured plane is placed first.
     */
    private void placeLabels(List<Track> list) {
        Styles.Style s = style;
        int n = list.size();
        ensureLabels(n);
        float k = labelK(s);
        boxCount = 0;
        // the HUD boxes, from prepareHud, already in scene coordinates
        for (int i = 0; i < 3; i++) {
            int b = 4 * i;
            if (hudBoxes[b + 2] > hudBoxes[b]) addBox(hudBoxes[b], hudBoxes[b + 1], hudBoxes[b + 2], hudBoxes[b + 3]);
        }
        for (int i = 0; i < n; i++) {
            Track t = list.get(i);
            float pr = (t.heli ? 24 : 16) * u;
            addBox(t.x - pr, t.y - pr, t.x + pr, t.y + pr);
        }
        int first = -1;
        for (int i = 0; i < n; i++) if (list.get(i).hex.equals(featured)) first = i;
        if (first >= 0) place(list.get(first), first, k);
        for (int i = 0; i < n; i++) if (i != first) place(list.get(i), i, k);
    }

    private void place(Track tr, int i, float k) {
        Styles.Style s = style;
        CharBuf t1 = labT1[i].clear(), t2 = labT2[i].clear();
        String cs = !tr.callsign.isEmpty() ? tr.callsign : !tr.reg.isEmpty() ? tr.reg : null;
        if (cs != null) {
            if (s.upper) t1.appendUpper(cs); else t1.append(cs);
        } else {
            t1.appendUpper(tr.hex);
        }
        altText(t2, tr.alt);
        if (tr.vr > 300) t2.append(" ↑");
        else if (tr.vr < -300) t2.append(" ↓");
        t2.append(" · ");
        speedText(t2, tr.gs);

        text.setTypeface(s.bold);
        text.setTextSize(19 * k);
        float w = text.measureText(t1.chars, 0, t1.len);
        text.setTypeface(s.regular);
        text.setTextSize(14.5f * k);
        w = Math.max(w, text.measureText(t2.chars, 0, t2.len));
        float h = 40 * k, gap = (tr.heli ? 28 : 20) * u, lu = labelU();
        int pref = tr.labelPos >= 0 && tr.labelPos < 4 ? tr.labelPos : 0;
        int chosen = -1;
        float cx0 = 0, cy0 = 0;
        for (int step = 0; step < 4; step++) {
            int o = step == 0 ? pref : (step <= pref ? step - 1 : step);
            boolean right = o < 2, above = o % 2 == 0;
            float x0 = right ? tr.x + gap : tr.x - gap - w, y0 = above ? tr.y - h + 6 * u : tr.y + 4 * u;
            if (!hit(x0 - 4 * lu, y0 - 2 * lu, x0 + w + 4 * lu, y0 + h + 2 * lu)) {
                chosen = o;
                cx0 = x0;
                cy0 = y0;
                addBox(x0 - 4 * lu, y0 - 2 * lu, x0 + w + 4 * lu, y0 + h + 2 * lu);
                break;
            }
        }
        if (chosen < 0) {
            chosen = pref;
            boolean right = chosen < 2, above = chosen % 2 == 0;
            cx0 = right ? tr.x + gap : tr.x - gap - w;
            cy0 = above ? tr.y - h + 6 * u : tr.y + 4 * u;
            addBox(cx0, cy0, cx0 + w, cy0 + h);
        }
        tr.labelPos = chosen;
        labRight[i] = chosen < 2;
        labX[i] = chosen < 2 ? cx0 : cx0 + w;
        labW[i] = w;
        labY0[i] = cy0;
    }

    /** FL350 / 4,550 ft, or 1,390 m in metric. */
    private void altText(CharBuf b, double ft) {
        if (config.metric()) {
            b.append(Math.round(ft * FT_M / 10) * 10, group).append(" m");
        } else if (ft >= 10000) {
            b.append("FL").appendPadded(Math.round(ft / 100), 3);
        } else {
            b.append(Math.round(ft / 50) * 50, group).append(" ft");
        }
    }

    private void speedText(CharBuf b, double kt) {
        if (config.metric()) b.append(Math.round(kt * KT_KMH), group).append(" km/h");
        else b.append(Math.round(kt), group).append(" kt");
    }

    // ---------- text sizes ----------

    /**
     * The clock's scale: the style's own (retro is bigger) times the clock_size setting, kept so the clock and its
     * count line (and the runway line, when it is on) take at most a third of the height inside the padding.
     */
    private float clockK(Styles.Style s) {
        return Config.fit(s.big * u * (config.clockSize / 100f), 0, config.runwayInfoOn() ? 102 : 78, sizeW,
                (sizeH - 112 * u) / 3);
    }

    /** The card's scale, as the clock's, kept so the card fits the width and 60% of the height inside the padding. */
    private float cardK(Styles.Style s) {
        return Config.fit(s.big * u * (config.cardSize / 100f), 520, 154, sizeW - 112 * u, (sizeH - 112 * u) * .6f);
    }

    /** The plane labels' scale for their text, as the clock's: the style's times label_size. */
    private float labelK(Styles.Style s) {
        return s.big * u * (config.labelSize / 100f);
    }

    /** Screen px per mockup px for the label's plate and boxes: u times label_size. */
    private float labelU() {
        return u * (config.labelSize / 100f);
    }

    // ---------- HUD ----------

    /**
     * Texts and boxes of the HUD for this frame, before the scene, so the plane labels can keep out of them.
     * Boxes go into hudBoxes in scene coordinates (the scene is drawn shifted by ox, oy).
     */
    private void prepareHud(Session ses, List<Track> list, float ox, float oy) {
        Styles.Style s = style;
        float k = s.big * u, kc = clockK(s), kd = cardK(s);
        // clock: rebuilt once a minute
        long now = System.currentTimeMillis();
        if (now / 60000 != clockMinute) {
            clockMinute = now / 60000;
            calendar.setTimeZone(java.util.TimeZone.getDefault());
            calendar.setTimeInMillis(now);
            boolean h24 = android.text.format.DateFormat.is24HourFormat(getContext());
            int hh = h24 ? calendar.get(Calendar.HOUR_OF_DAY) : (calendar.get(Calendar.HOUR) == 0 ? 12 : calendar.get(Calendar.HOUR));
            clock.clear();
            if (h24) clock.appendPadded(hh, 2); else clock.append(hh, (char) 0);
            clock.append(':').appendPadded(calendar.get(Calendar.MINUTE), 2);
            if (!h24) clock.append(' ').append(new java.text.DateFormatSymbols().getAmPmStrings()[calendar.get(Calendar.AM_PM)]);
        }
        int airborne = ses.traffic.airborne();
        if (airborne != countValue) {
            countValue = airborne;
            count.clear();
            if (roamer != null && roamer.shown() != Roamer.HOME) {
                count.append(getResources().getStringArray(R.array.busy_places)[roamer.shown()]).append(" · ");
            }
            count.append(getResources().getQuantityString(R.plurals.planes_in_air, airborne, airborne));
        }
        runwayText(ses.traffic.runways(), SystemClock.elapsedRealtime() / 1000.0);
        text.setTypeface(s.light ? s.thin : s.regular);
        text.setTextSize(54 * kc);
        float cw = text.measureText(clock.chars, 0, clock.len);
        text.setTypeface(s.regular);
        text.setTextSize(15 * kc);
        cw = Math.max(cw, text.measureText(count.chars, 0, count.len));
        runwayW = runwayShown ? text.measureText(runwayLine.chars, 0, runwayLine.len) : 0;
        cw = Math.max(cw, runwayW);
        float pad = 56 * u, extra = runwayShown ? RUNWAY_LINE * kc : 0;
        float x = cornerX(clockCorner, cw, pad), y = cornerY(clockCorner, 54 * kc + extra, pad);
        setHudBox(0, x, y, x + cw, y + 78 * kc + extra, ox, oy);

        // status: the map first, then the flight data
        statusLine(ses);
        text.setTextSize(13 * k);
        float aw = text.measureText(attribution.chars, 0, attribution.len);
        float sw = status.len > 0 ? text.measureText(status.chars, 0, status.len) : 0;
        float apad = 40 * u;
        float ax = cornerX(attrCorner, Math.max(aw, sw), apad), ay = cornerY(attrCorner, 14 * u, apad);
        setHudBox(1, ax, ay - (status.len > 0 ? 24 * k : 0), ax + Math.max(aw, sw), ay + 16 * u, ox, oy);

        // the card
        cardTrack = ses.traffic.track(featured);
        if (cardTrack == null) {
            setHudBox(2, 0, 0, 0, 0, 0, 0);
            return;
        }
        Track tr = cardTrack;
        cardTitle.clear();
        String cs = !tr.callsign.isEmpty() ? tr.callsign : !tr.reg.isEmpty() ? tr.reg : null;
        if (cs == null) cardTitle.appendUpper(tr.hex);
        else if (s.upper) cardTitle.appendUpper(cs);
        else cardTitle.append(cs);
        cardLine1.clear();
        if (!tr.type.isEmpty()) cardLine1.append(tr.type);
        if (!tr.desc.isEmpty()) {
            if (cardLine1.len > 0) cardLine1.append(" · ");
            cardLine1.appendTitle(tr.desc);
        }
        if (!tr.reg.isEmpty()) {
            if (cardLine1.len > 0) cardLine1.append(" · ");
            cardLine1.append(tr.reg);
        }
        cardAirline.clear();
        if (!airline.isEmpty()) cardAirline.append(airline);
        cardRouteShown = false;
        Route r = route;
        RunwayUse.Sign sg = localSign;
        RunwayUse rwu = ses.traffic.runways();
        if (r != null) {
            cardRoute.clear();
            cardRoute.append(code(r.fromCode)).append(' ');
            appendShort(cardRoute, r.fromName);
            cardRoute.append("  →  ").append(code(r.toCode)).append(' ');
            appendShort(cardRoute, r.toName);
            cardRouteShown = true;
        } else if (sg != null && rwu != null) {
            // Seen here: "BUD · landing 13R", from the aircraft itself rather than a route list.
            cardRoute.clear();
            cardRoute.append(rwu.code).append(" · ").append(sg.mode == RunwayUse.LANDING ? rwLanding : rwTakingOff)
                    .append(' ').append(sg.designator);
            cardRouteShown = true;
        }
        cardLine3.clear();
        altText(cardLine3, tr.alt);
        cardLine3.append(" · ");
        if (tr.vr > 300 || tr.vr < -300) {
            cardLine3.append(tr.vr > 0 ? "↑ " : "↓ ");
            if (config.metric()) {
                long tenths = Math.round(Math.abs(tr.vr) * FT_M / 60 * 10);
                cardLine3.append(tenths / 10, group).append(decimal).append((char) ('0' + tenths % 10));
                cardLine3.append(' ').append(ms);
            } else {
                cardLine3.append(Math.round(Math.abs(tr.vr)), group).append(' ').append(fpm);
            }
        } else {
            cardLine3.append(levelText);
        }
        cardLine3.append(" · ");
        speedText(cardLine3, tr.gs);
        cardLine3.append(" · ").append(Math.round(tr.trk) % 360, (char) 0).append('°');
        int lines = (cardRouteShown ? 2 : 1) + 1;
        float need = textW(cardTitle, s.bold, 32 * kd);
        if (cardAirline.len > 0) need += 14 * kd + textW(cardAirline, s.regular, 19 * kd);
        need = Math.max(need, textW(cardLine1, s.regular, 17 * kd));
        if (cardRouteShown) need = Math.max(need, textW(cardRoute, s.regular, 17 * kd));
        need = Math.max(need, textW(cardLine3, s.regular, 15 * kd));
        // rounded up to 20 card px, so the card does not twitch as the figures change
        cardW = Math.min(520 * kd, Math.max(300 * kd, (float) Math.ceil((need + 48 * kd) / (20 * kd)) * 20 * kd));
        float cw2 = cardW, ch = (64 + lines * 30) * kd;
        float cx = cornerX(cardCorner, cw2, pad), cy = cornerY(cardCorner, ch, pad);
        setHudBox(2, cx, cy, cx + cw2, cy + ch, ox, oy);
    }

    /** The runway line's own step below the count line, in clock px. */
    private static final float RUNWAY_LINE = 24;

    /** Fills runwayLine for this frame; runwayShown says whether there is one. */
    private void runwayText(RunwayUse ru, double mono) {
        if (ru == null) {
            runwayShown = false;
            return;
        }
        int ago = ru.agoMinutes(mono);
        if (ru != runwayFor || ru.version() != runwayVersion || ago != runwayAgo) {
            runwayFor = ru;
            runwayVersion = ru.version();
            runwayAgo = ago;
            runwayShown = ru.text(runwayLine, rwLanding, rwTakingOff, rwRunway, rwAgo, mono);
        }
    }

    private static String code(String c) {
        return c == null ? "" : c;
    }

    /** The mockup's short(): an airport's name without "International Airport", at most three words. */
    private static void appendShort(CharBuf b, String name) {
        if (name == null) return;
        int end = name.length();
        for (String t : NAME_TAILS) {
            if (end >= t.length() && name.regionMatches(true, end - t.length(), t, 0, t.length())) end -= t.length();
        }
        int words = 0;
        for (int i = 0; i < end; i++) {
            char c = name.charAt(i);
            if (c == ' ' && ++words == 3) break;
            b.append(c);
        }
    }

    private void setHudBox(int i, float x0, float y0, float x1, float y1, float ox, float oy) {
        int b = 4 * i;
        hudBoxes[b] = x0 + hudDx - ox;
        hudBoxes[b + 1] = y0 + hudDy - oy;
        hudBoxes[b + 2] = x1 + hudDx - ox;
        hudBoxes[b + 3] = y1 + hudDy - oy;
    }

    private void statusLine(Session ses) {
        status.clear();
        long now = SystemClock.elapsedRealtime();
        if (ses.map == null) {
            long retry = ses.mapRetryAt;
            if (retry > now) {
                status.append(mapFailed[0]);
                wait(status, retry - now);
                status.append(mapFailed[1]);
                return;
            }
            int p = ses.mapPercent;
            status.append(loadingMap[0]).append(Math.max(0, p), (char) 0).append(loadingMap[1]);
            return;
        }
        if (!ses.polled) {
            status.append(waiting);
        } else if (!ses.pollOk) {
            status.append(noData[0]);
            wait(status, Math.max(0, ses.pollRetryAt - now));
            status.append(noData[1]);
        }
    }

    /** "45 s" or "2 min". */
    private void wait(CharBuf b, long ms) {
        long s = (ms + 999) / 1000;
        if (s < 60) b.append(inSeconds[0]).append(s, (char) 0).append(inSeconds[1]);
        else b.append(inMinutes[0]).append((s + 59) / 60, (char) 0).append(inMinutes[1]);
    }

    /** Retro: scanlines that move with the map, and a dark vignette. */
    private void drawScan(Canvas c, float oy) {
        float scale = Math.max(1, Math.round(u));
        matrix.setScale(scale, scale);
        matrix.postTranslate(0, Math.round(oy));
        scanShader.setLocalMatrix(matrix);
        shade.setShader(scanShader);
        c.drawRect(0, 0, sizeW, sizeH, shade);
        shade.setShader(vignette);
        c.drawRect(0, 0, sizeW, sizeH, shade);
        shade.setShader(null);
    }

    private void drawHud(Canvas c, Styles.Style s) {
        float k = s.big * u, a = hudA;
        float kc = clockK(s);
        c.save();
        c.translate(hudDx, hudDy);
        float pad = 56 * u;
        text.setTextAlign(Paint.Align.LEFT);

        // clock and plane count
        text.setTypeface(s.light ? s.thin : s.regular);
        text.setTextSize(54 * kc);
        float cw = text.measureText(clock.chars, 0, clock.len);
        float extra = runwayShown ? RUNWAY_LINE * kc : 0;
        float x = cornerX(clockCorner, cw, pad), y = cornerY(clockCorner, 54 * kc + extra, pad);
        text.setColor(Styles.alpha(s.hud, a * .85f));
        c.drawText(clock.chars, 0, clock.len, x, y + 46 * kc, text);
        text.setTypeface(s.regular);
        text.setTextSize(15 * kc);
        text.setColor(Styles.alpha(s.hud, a * .55f));
        // With a place's name in front it can be wider than the clock too.
        float nx = Math.min(x, sizeW - pad - text.measureText(count.chars, 0, count.len));
        c.drawText(count.chars, 0, count.len, nx, y + 72 * kc, text);
        // Under the clock, as the count; moved left in a right corner when it is wider than the clock.
        if (runwayShown) {
            float rx = Math.min(x, sizeW - pad - runwayW);
            c.drawText(runwayLine.chars, 0, runwayLine.len, rx, y + (72 + RUNWAY_LINE) * kc, text);
        }

        // attribution (adsb.fi's terms ask for it), always; the status line above it
        text.setTextSize(13 * k);
        text.setColor(Styles.alpha(s.hud, a * .5f));
        float apad = 40 * u;
        float aw = text.measureText(attribution.chars, 0, attribution.len);
        float ax = cornerX(attrCorner, aw, apad), ay = cornerY(attrCorner, 14 * u, apad);
        c.drawText(attribution.chars, 0, attribution.len, ax, ay + 12 * u, text);
        if (status.len > 0) {
            float sw = text.measureText(status.chars, 0, status.len);
            float sx = cornerX(attrCorner, sw, apad);
            text.setColor(Styles.alpha(s.hud, a * .7f));
            c.drawText(status.chars, 0, status.len, sx, ay + 12 * u - 22 * k, text);
        }

        // the card
        Track tr = cardTrack;
        if (tr != null) {
            float kd = cardK(s);
            int lines = (cardRouteShown ? 2 : 1) + 1;
            float cw2 = cardW, ch = (64 + lines * 30) * kd;
            float cx = cornerX(cardCorner, cw2, pad), cy = cornerY(cardCorner, ch, pad);
            float ca = a * Math.min(1, tr.alpha);
            rect.set(cx, cy, cx + cw2, cy + ch);
            float radius = "retro".equals(s.id) ? 0 : 14 * kd;
            fill.setColor(Styles.alpha(s.hudBg, ca));
            c.drawRoundRect(rect, radius, radius, fill);
            stroke.setColor(Styles.alpha(s.hud, ca * (s.light ? .12f : .3f)));
            stroke.setStrokeWidth(Math.max(1, u));
            c.drawRoundRect(rect, radius, radius, stroke);
            text.setColor(Styles.alpha(s.hud, ca));
            text.setTypeface(s.bold);
            text.setTextSize(32 * kd);
            c.drawText(cardTitle.chars, 0, cardTitle.len, cx + 24 * kd, cy + 46 * kd, text);
            float titleW = text.measureText(cardTitle.chars, 0, cardTitle.len);
            text.setTypeface(s.regular);
            float max = cw2 - 48 * kd, yy = cy + 46 * kd;
            if (cardAirline.len > 0 && max - titleW - 14 * kd > 40 * kd) {
                cardText(c, cardAirline, cx + 24 * kd + titleW + 14 * kd, yy, max - titleW - 14 * kd, 19 * kd,
                        Styles.alpha(s.hud, ca * .75f));
            }
            yy += 30 * kd;
            cardText(c, cardLine1, cx + 24 * kd, yy, max, 17 * kd, Styles.alpha(s.hud, ca * .8f));
            if (cardRouteShown) {
                yy += 30 * kd;
                cardText(c, cardRoute, cx + 24 * kd, yy, max, 17 * kd, Styles.alpha(s.hud, ca * .9f));
            }
            yy += 30 * kd;
            cardText(c, cardLine3, cx + 24 * kd, yy, max, 15 * kd, Styles.alpha(s.hud, ca * .65f));
        }
        c.restore();
    }

    /** A card line's width in px at this typeface and size. */
    private float textW(CharBuf b, android.graphics.Typeface face, float size) {
        text.setTypeface(face);
        text.setTextSize(size);
        return text.measureText(b.chars, 0, b.len);
    }

    /** One card line, shortened with an ellipsis to fit, as the mockup's fit(). */
    private void cardText(Canvas c, CharBuf b, float x, float y, float max, float size, int colour) {
        text.setTextSize(size);
        text.setColor(colour);
        while (b.len > 4 && text.measureText(b.chars, 0, b.len) > max) {
            b.len -= 2;
            b.append('…');
        }
        c.drawText(b.chars, 0, b.len, x, y, text);
    }
}
