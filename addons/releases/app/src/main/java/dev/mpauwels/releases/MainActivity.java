package dev.mpauwels.releases;

import android.app.Activity;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.SpannableString;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.format.DateFormat;
import android.text.style.AbsoluteSizeSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.TypefaceSpan;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONException;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The tile and module card open this: what was added last, what Sonarr and Radarr release today, and what comes
 * in the next days, as past, present and future. Today is the lit panel, with a link to the queue at its foot.
 * OK on the link opens the Downloads view, and Back closes it. A title has no action of its own. It
 * reads the servers each time this screen opens and again when the day changes, then the queue once a minute
 * while the screen shows, and never in the background. Each minute the states of the releases follow the clock and the queue.
 */
public class MainActivity extends Activity {
    private static final int PAPER = Row.PAPER, QUIET = Row.QUIET, GREEN = 0xFF7BD88F, RED = 0xFFFF6B5E, AMBER = 0xFFF0C05A;
    private static final int DAYS_AHEAD = 7, ADDED_SHOWN = 15;
    /** Sonarr and Radarr ask their download clients about once a minute, so a faster read shows the same numbers. */
    private static final long REFRESH_MS = 60_000;
    private static final String QUEUE = "queue";

    private interface Sink {
        void take(String body) throws JSONException;
    }

    /** What one read of the servers gives. */
    private static final class Page {
        final List<Release> calendar = new ArrayList<>();
        final List<Release> added = new ArrayList<>();
        final List<Download> downloads = new ArrayList<>();
        final List<String> problems = new ArrayList<>();
        int queued;
        /** A server's queue is not known: it was not read well, or its server did not answer before. */
        boolean queueUnread;
    }

    /** One column of a view: where its rows go, the figure beside its heading, and the place under its rows. */
    private static final class Column {
        LinearLayout box, rows, foot;
        TextView count;
    }

    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService net = Executors.newSingleThreadExecutor();
    private Posters posters;
    private TextView title, date;
    private LinearLayout page, home, downloads;
    private Column added, today, coming, going, blocked;
    private Config config;
    /** The Downloads view shows instead of the three columns. */
    private boolean open;
    /** Counts the full reads: work that an earlier read started is dropped. */
    private volatile int run;
    /** The day of the last full read that finished, and whether it had no problem; null until one finished. */
    private LocalDate readDay;
    private boolean readClean;
    /** The last full read, its day, and what the calendar showed from it: the minute refresh redraws when that changes. */
    private Page last;
    private LocalDate lastDay;
    private String shownStates = "";
    /** When the queue was last read well, and whether the latest queue read failed. */
    private long queueOkAt;
    private boolean queueStale;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Words.load(this);
        posters = new Posters(this);
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(Row.GROUND);
        page.setPadding(px(48), px(28), px(48), px(24));

        LinearLayout header = new LinearLayout(this);
        title = Row.text(this, getString(R.string.app_name), 26, PAPER);
        header.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        date = Row.text(this, longDate(LocalDate.now()), 14, QUIET);
        header.addView(date);
        page.addView(header);

        home = new LinearLayout(this);
        // Past, present, future. The focus still starts in Today: focusFirst() asks that column first.
        added = column(home, getString(R.string.recently_added), QUIET, 1f, 0, false);
        today = column(home, getString(R.string.today), PAPER, 1.35f, px(20), true);
        coming = column(home, getString(R.string.coming_up), QUIET, 1f, px(20), false);
        // Both views are laid out at all times, one of them invisible: a view that was GONE has no size, and cannot take the focus.
        FrameLayout views = new FrameLayout(this);
        views.addView(home);
        downloads = new LinearLayout(this);
        going = column(downloads, getString(R.string.downloading), PAPER, 1.35f, 0, true);
        blocked = column(downloads, getString(R.string.blocked), RED, 1f, px(20), false);
        downloads.setVisibility(View.INVISIBLE);
        views.addView(downloads);
        LinearLayout.LayoutParams rest = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        rest.topMargin = px(16);
        page.addView(views, rest);
        setContentView(page);
    }

    /** One column: its heading with a figure beside it, the rows in a scroll view, and a foot. The stage is the lit panel. */
    private Column column(LinearLayout body, String heading, int colour, float weight, int leftMargin, boolean stage) {
        Column c = new Column();
        c.box = new LinearLayout(this);
        c.box.setOrientation(LinearLayout.VERTICAL);
        if (stage) c.box.setBackgroundResource(R.drawable.stage_background);
        // The headings of all columns stand on one line: the stage has its padding inside, the others have it above.
        c.box.setPadding(stage ? px(14) : 0, px(14), stage ? px(14) : 0, stage ? px(8) : 0);
        LinearLayout top = new LinearLayout(this);
        top.setGravity(android.view.Gravity.BOTTOM);
        top.setPadding(px(10), 0, px(10), px(8));
        TextView name = Row.text(this, heading, 18, colour);
        name.setTypeface(Row.MEDIUM);
        top.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        c.count = Row.text(this, "", 12, QUIET);
        top.addView(c.count);
        c.box.addView(top);
        ScrollView scroll = new ScrollView(this);
        // A scroll view without a focusable row takes the focus itself, and the highlight is then nowhere.
        scroll.setFocusable(false);
        c.rows = new LinearLayout(this);
        c.rows.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(c.rows);
        c.box.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        c.foot = new LinearLayout(this);
        c.foot.setOrientation(LinearLayout.VERTICAL);
        c.box.addView(c.foot);
        LinearLayout.LayoutParams place = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, weight);
        place.leftMargin = leftMargin;
        body.addView(c.box, place);
        return c;
    }

    @Override
    protected void onResume() {
        super.onResume();
        reload(true);
    }

    private void clear() {
        for (Column c : new Column[] {added, today, coming, going, blocked}) {
            c.rows.removeAllViews();
            c.foot.removeAllViews();
            c.count.setText("");
        }
    }

    /** A retry (fresh false) keeps the rows on screen until the new read arrives. */
    private void reload(boolean fresh) {
        int mine = ++run;
        LocalDate day = LocalDate.now();
        date.setText(longDate(day));
        if (fresh) clear();
        config = Config.load(this);
        if (config == null || config.sonarr == null && config.radarr == null) {
            clear();
            note(today.rows, getString(R.string.no_server), 13, QUIET);
            return;
        }
        ZoneId zone = ZoneId.systemDefault();
        if (fresh) today.count.setText(R.string.reading);
        net.execute(() -> {
            // A read still queued when its screen went away, or a newer read began, is not sent.
            if (mine != run) return;
            Page page = read(config, day, zone);
            main.post(() -> {
                if (mine != run || isFinishing()) return;
                clear();
                last = page;
                lastDay = day;
                queueStale = page.queueUnread;
                if (!queueStale) queueOkAt = System.currentTimeMillis();
                show(config, page, day, mine);
                readDay = day;
                readClean = page.problems.isEmpty();
                showQueue(page, mine);
                refreshLater(mine);
            });
        });
    }

    /** Reads the queue again after a while, for as long as this screen shows. A queue read that fails keeps the old list and marks it as not updated; a new day or a full read with problems brings a full read. */
    private void refreshLater(int mine) {
        main.postDelayed(() -> {
            if (mine != run) return;
            if (!LocalDate.now().equals(readDay) || !readClean) {
                reload(false);
                return;
            }
            net.execute(() -> {
                if (mine != run) return;
                Page page = new Page();
                readQueue(config.radarr, config.sonarr, page);
                main.post(() -> {
                    if (mine != run || isFinishing()) return;
                    if (!page.queueUnread) {
                        last.downloads.clear();
                        last.downloads.addAll(page.downloads);
                        last.queued = page.queued;
                        queueOkAt = System.currentTimeMillis();
                        queueStale = false;
                    } else {
                        queueStale = true;
                    }
                    String now = states(last, lastDay, System.currentTimeMillis());
                    if (leftQueue(shownStates, now)) {
                        // The calendar's hasFile is from the old read, so a finished download needs a new one.
                        reload(false);
                        return;
                    }
                    if (!shownStates.equals(now)) {
                        // The same rows come again in the same order: the focus goes back to its place in its column.
                        // The foot is not cleared, so the Downloads link keeps the focus too.
                        View focused = getCurrentFocus();
                        LinearLayout column = null;
                        int place = -1;
                        for (Column c : new Column[] {added, today, coming}) {
                            int i = c.rows.indexOfChild(focused);
                            if (i >= 0) {
                                column = c.rows;
                                place = i;
                            }
                            c.rows.removeAllViews();
                        }
                        show(config, last, lastDay, mine);
                        if (column != null && place < column.getChildCount()) column.getChildAt(place).requestFocus();
                    }
                    showQueue(last, mine);
                    refreshLater(mine);
                });
            });
        }, REFRESH_MS);
    }

    @Override
    protected void onPause() {
        // Nothing reads while the screen is away: the pending read is dropped, and onResume starts over.
        run++;
        main.removeCallbacksAndMessages(null);
        super.onPause();
    }

    @Override
    public void onBackPressed() {
        if (open) close();
        else super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        net.shutdownNow();
        super.onDestroy();
    }

    private Page read(Config config, LocalDate day, ZoneId zone) {
        Page p = new Page();
        LocalDate to = day.plusDays(DAYS_AHEAD);
        Config.Server r = config.radarr, s = config.sonarr;
        boolean films = r != null && get("Radarr", r, Arr.calendarUrl(r, day, to, false), p, body -> p.calendar.addAll(Arr.films(body, r.types, day, to)));
        if (films) get("Radarr", r, Arr.historyUrl(r, true), p, body -> p.added.addAll(Arr.added(body, zone)));
        boolean series = s != null && get("Sonarr", s, Arr.calendarUrl(s, day, to, true), p, body -> p.calendar.addAll(Arr.episodes(body, zone, day, to)));
        if (series) get("Sonarr", s, Arr.historyUrl(s, false), p, body -> p.added.addAll(Arr.added(body, zone)));
        // A server that did not answer above is not asked again.
        readQueue(films ? r : null, series ? s : null, p);
        if (r != null && !films || s != null && !series) p.queueUnread = true;
        // Within a day the films come first: they have no time.
        p.calendar.sort(Comparator.comparing((Release x) -> x.day).thenComparingLong(x -> x.atMs).thenComparing(x -> x.title));
        p.added.sort(Comparator.comparingLong((Release x) -> -x.atMs));
        return p;
    }

    /** The queues of the servers that are not null, as one list in the order of the screen. A problem here makes the queue unread. */
    private void readQueue(Config.Server radarr, Config.Server sonarr, Page p) {
        int before = p.problems.size();
        if (radarr != null) get("Radarr", radarr, Arr.queueUrl(radarr, true), p, body -> queued(p, Arr.queue(body)));
        if (sonarr != null) get("Sonarr", sonarr, Arr.queueUrl(sonarr, false), p, body -> queued(p, Arr.queue(body)));
        if (p.problems.size() > before) p.queueUnread = true;
        p.downloads.sort(Download.ORDER);
    }

    private static void queued(Page p, Arr.Queue q) {
        p.queued += q.total;
        p.downloads.addAll(q.downloads);
    }

    /**
     * One request. A failure adds a problem, so that an error never looks like an empty list. False when the
     * server did not answer well: its other requests are then not tried.
     */
    private boolean get(String name, Config.Server server, String url, Page p, Sink sink) {
        Http.Reply r = Http.get(url, server.key);
        if (!r.ok()) {
            p.problems.add(r.code == 0 ? getString(R.string.problem_no_answer, name, r.error)
                    : r.code == 401 ? getString(R.string.problem_key, name) : getString(R.string.problem_code, name, r.code));
            return false;
        }
        try {
            sink.take(r.body());
        } catch (JSONException | RuntimeException e) {
            p.problems.add(getString(R.string.problem_unreadable, name));
        }
        return true;
    }

    private void show(Config config, Page p, LocalDate day, int mine) {
        long now = System.currentTimeMillis();
        java.text.DateFormat clock = DateFormat.getTimeFormat(this);
        for (String problem : p.problems) note(today.rows, problem, 13, RED);
        int count = 0;
        LocalDate heading = null;
        Release next = null;
        for (Release r : p.calendar) {
            boolean film = r.atMs == Release.NO_TIME;
            String time = film ? "" : clock.format(new Date(r.atMs));
            boolean later = r.notAired(day, now);
            Download inQueue = r.hasFile ? null : bringing(r, p.downloads);
            String state = getString(r.hasFile ? R.string.state_downloaded
                    : inQueue != null ? (inQueue.blocked ? R.string.state_blocked : R.string.state_downloading)
                    : later ? R.string.state_not_aired : r.monitored ? R.string.state_missing : R.string.state_not_monitored);
            int colour = r.hasFile ? GREEN : inQueue != null ? (inQueue.blocked ? RED : PAPER) : later || !r.monitored ? QUIET : AMBER;
            if (r.day.equals(day)) {
                count++;
                add(today, Row.card(this, r.title, time, r.detail, state, colour), r, config, mine);
            } else {
                if (next == null) next = r;
                if (!r.day.equals(heading)) note(coming.rows, dayLabel(r.day, day), 12, QUIET);
                heading = r.day;
                // "Not aired yet" is what every line here would say, so only the other two states show.
                add(coming, Row.line(this, film ? Words.film : time, named(r.title, r.detail), r.hasFile || inQueue != null || !later ? state : "", colour), r, config, mine);
            }
        }
        if (count == 0 && p.problems.isEmpty()) nothingToday(next, day, clock);
        if (heading == null && p.problems.isEmpty()) note(coming.rows, getString(R.string.nothing_next_days, DAYS_AHEAD), 12, QUIET);
        for (Release r : p.added.subList(0, Math.min(ADDED_SHOWN, p.added.size()))) {
            String when = (r.day.equals(day) ? "" : shortDay(r.day) + " ") + clock.format(new Date(r.atMs));
            add(added, Row.card(this, r.title, when, r.detail, r.quality, QUIET), r, config, mine);
        }
        today.count.setText(count > 0 ? getResources().getQuantityString(R.plurals.releases_count, count, count)
                : p.problems.isEmpty() ? "" : getString(R.string.no_list));
        shownStates = states(p, day, now);
    }

    /** True when a release that the queue brought (code d or b, at odd places) is no longer in it. */
    private static boolean leftQueue(String before, String after) {
        for (int i = 1; i < before.length() && i < after.length(); i += 2) {
            if (before.charAt(i) != '-' && after.charAt(i) == '-') return true;
        }
        return false;
    }

    /** What decides the state shown for each calendar release: not aired yet, and whether the queue brings it, blocked or not. */
    private static String states(Page p, LocalDate day, long now) {
        StringBuilder s = new StringBuilder();
        for (Release r : p.calendar) {
            Download d = r.hasFile ? null : bringing(r, p.downloads);
            s.append(r.notAired(day, now) ? 'n' : 'a').append(d == null ? '-' : d.blocked ? 'b' : 'd');
        }
        return s.toString();
    }

    /**
     * The queue: the link at the foot of Today, with the two numbers that matter on the home view, and every
     * download on the Downloads view. The focus stays on the download it was on.
     */
    private void showQueue(Page p, int mine) {
        String stale = queueOkAt == 0 ? getString(R.string.not_updated)
                : getString(R.string.not_updated_since, DateFormat.getTimeFormat(this).format(new Date(queueOkAt)));
        View focused = getCurrentFocus();
        Object tag = focused == null ? null : focused.getTag();
        boolean lost = focused == null || tag != null;
        List<Download> downloading = new ArrayList<>(), stuck = new ArrayList<>();
        for (Download d : p.downloads) (d.blocked ? stuck : downloading).add(d);

        today.foot.removeAllViews();
        if (!p.downloads.isEmpty()) {
            SpannableStringBuilder info = new SpannableStringBuilder(getString(R.string.in_queue, p.queued));
            // The link has room for the words only: the Downloads view gives the time.
            if (queueStale) info.append(", ").append(tint(getString(R.string.not_updated), AMBER));
            if (!stuck.isEmpty()) info.append(", ").append(tint(getString(R.string.blocked_count, stuck.size()), RED));
            View rule = new View(this);
            rule.setBackgroundColor(Row.GROUND);
            LinearLayout.LayoutParams line = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, px(1));
            line.setMargins(0, px(6), 0, px(3));
            today.foot.addView(rule, line);
            Row link = Row.link(this, getString(R.string.downloads), info);
            link.setTag(QUEUE);
            link.setId(View.generateViewId());
            link.setNextFocusDownId(link.getId());
            link.setOnClickListener(v -> open());
            today.foot.addView(link, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        going.rows.removeAllViews();
        blocked.rows.removeAllViews();
        for (Download d : downloading) {
            card(going, d, Row.card(this, d.title, d.when(), d.line(), d.percent() + "%", QUIET).bar(d.percent()), mine);
        }
        if (downloading.isEmpty()) note(going.rows, getString(R.string.nothing_downloading), 12, QUIET);
        // The reason takes the detail line, so the episode moves beside the title: its number only, a name would push the title out.
        for (Download d : stuck) card(blocked, d, Row.card(this, d.title, d.detail.replaceFirst(",.*", ""), d.reason, "", QUIET), mine);
        going.count.setText(queueStale ? stale
                : getResources().getQuantityString(R.plurals.downloads_count, downloading.size(), downloading.size()));
        blocked.count.setText(getResources().getQuantityString(R.plurals.imports_count, stuck.size(), stuck.size()));
        // Without a blocked import the list has the whole width.
        blocked.box.setVisibility(stuck.isEmpty() ? View.GONE : View.VISIBLE);

        View link = today.foot.findViewWithTag(QUEUE);
        pin(today.rows, link == null ? View.NO_ID : link.getId());
        for (Column c : new Column[] {added, coming, going, blocked}) pin(c.rows, View.NO_ID);
        View again = tag == null ? null : page.findViewWithTag(tag);
        if (again != null && again.isFocusable() && again.isShown()) again.requestFocus();
        else if (lost) focusFirst();
    }

    private void card(Column column, Download d, Row row, int mine) {
        row.setTag(d.key);
        column.rows.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        poster(row, d.film ? config.radarr : config.sonarr, d.film, d.mediaId, mine);
    }

    /** The first row of the view that shows. A scroll view does not pass the focus on to rows that are not laid out yet. */
    private void focusFirst() {
        for (LinearLayout rows : open ? new LinearLayout[] {going.rows, blocked.rows}
                : new LinearLayout[] {today.rows, today.foot, coming.rows, added.rows}) {
            for (int i = 0; i < rows.getChildCount(); i++) {
                if (rows.getChildAt(i).isFocusable() && rows.getChildAt(i).requestFocus()) return;
            }
        }
    }

    /** The download in the queue that brings this release, or null. */
    private static Download bringing(Release r, List<Download> queue) {
        for (Download d : queue) if (d.brings(r)) return d;
        return null;
    }

    /** A title with its detail after it, smaller and quiet, in one line that can scroll as a whole. */
    private CharSequence named(String title, String detail) {
        if (detail.isEmpty()) return title;
        SpannableStringBuilder s = new SpannableStringBuilder(title).append("  ");
        int from = s.length();
        s.append(detail);
        s.setSpan(new ForegroundColorSpan(QUIET), from, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        s.setSpan(new AbsoluteSizeSpan(12, true), from, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        s.setSpan(new TypefaceSpan("sans-serif"), from, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return s;
    }

    /** At the ends of a column Up stays there, and Down goes to downId, or stays there too without one. */
    private static void pin(LinearLayout column, int downId) {
        View first = null, last = null;
        for (int i = 0; i < column.getChildCount(); i++) {
            View v = column.getChildAt(i);
            if (!v.isFocusable()) continue;
            // A row that was the last one before this read of the queue is free again.
            v.setNextFocusUpId(View.NO_ID);
            v.setNextFocusDownId(View.NO_ID);
            if (first == null) first = v;
            last = v;
        }
        if (first == null) return;
        if (first.getId() == View.NO_ID) first.setId(View.generateViewId());
        first.setNextFocusUpId(first.getId());
        if (last.getId() == View.NO_ID) last.setId(View.generateViewId());
        last.setNextFocusDownId(downId == View.NO_ID ? last.getId() : downId);
    }

    private void open() {
        open = true;
        home.setVisibility(View.INVISIBLE);
        downloads.setVisibility(View.VISIBLE);
        title.setText(R.string.downloads);
        focusFirst();
    }

    private void close() {
        open = false;
        downloads.setVisibility(View.INVISIBLE);
        home.setVisibility(View.VISIBLE);
        title.setText(R.string.app_name);
        View link = today.foot.findViewWithTag(QUEUE);
        if (link == null || !link.requestFocus()) focusFirst();
    }

    private void add(Column column, Row row, Release r, Config config, int mine) {
        column.rows.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        if (row.poster != null) poster(row, r.film ? config.radarr : config.sonarr, r.film, r.mediaId, mine);
    }

    /** A poster that was shown before is set at once, so that a new read of the queue does not blink. */
    private void poster(Row row, Config.Server server, boolean film, int mediaId, int mine) {
        Bitmap ready = posters.shown(server, film, mediaId);
        if (ready != null) {
            row.poster.setImageBitmap(ready);
            return;
        }
        net.execute(() -> {
            if (mine != run) return;
            Bitmap bitmap = posters.load(server, film, mediaId);
            if (bitmap != null) main.post(() -> {
                if (mine == run) row.poster.setImageBitmap(bitmap);
            });
        });
    }

    /** The line in an empty Today column, with the next release when there is one. */
    private void nothingToday(Release next, LocalDate day, java.text.DateFormat clock) {
        note(today.rows, getString(R.string.nothing_today), 16, PAPER);
        if (next == null) return;
        String when = dayLabel(next.day, day) + (next.atMs == Release.NO_TIME ? "" : " " + clock.format(new Date(next.atMs)));
        note(today.rows, getString(R.string.next_release, when, next.title), 12, QUIET).setPadding(px(10), px(2), px(10), 0);
    }

    /** A line that takes no focus and may wrap: a day heading, a problem, an empty column. */
    private TextView note(LinearLayout column, CharSequence text, int size, int colour) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(size);
        t.setTextColor(colour);
        t.setPadding(px(10), px(column.getChildCount() == 0 ? 0 : 10), px(10), px(2));
        column.addView(t, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return t;
    }

    private static SpannableString tint(String text, int colour) {
        SpannableString s = new SpannableString(text);
        s.setSpan(new ForegroundColorSpan(colour), 0, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return s;
    }

    /** A date in the order of the TV's language, from a skeleton such as "EEEEdMMMM". */
    private static String date(LocalDate d, String skeleton) {
        Locale locale = Locale.getDefault();
        return d.format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale));
    }

    private static String longDate(LocalDate d) {
        return date(d, "EEEEdMMMM");
    }

    private static String shortDay(LocalDate d) {
        return date(d, "EEEd");
    }

    private String dayLabel(LocalDate d, LocalDate today) {
        return d.equals(today.plusDays(1)) ? getString(R.string.tomorrow) : longDate(d);
    }

    private int px(int dp) {
        return Row.dp(this, dp);
    }
}
