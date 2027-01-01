package home.phoneremote;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.SystemClock;
import android.util.Log;

import org.json.JSONException;
import org.json.JSONObject;

import java.net.Inet4Address;

/** Keeps the remote reachable: the HTTPS server, the .local name, the key helper and the sharing switch. */
public final class RemoteService extends Service implements Server.Actions {
    private static final long TYPING_MS = 60_000, SHARE_WAIT_MS = 5 * 60_000, SHARE_LOST_MS = 60_000;
    /** ADB is open to the home network while the helper runs, so both go off this long after the last key. */
    private static final long IDLE_MS = 2 * 60_000;
    private static volatile RemoteService self;

    private final Vendor vendor = new Vendor();
    private HelperLink helper;
    private Server server;
    private Mdns mdns;
    private WifiManager.MulticastLock multicast;
    private Handler work;
    private volatile boolean sharing, shareSeen, shareCut;
    private volatile long typingUntil, shareUntil, lastUse = SystemClock.elapsedRealtime();
    private ConnectivityManager.NetworkCallback network;

    static void restart(Context c) {
        RemoteService s = self;
        if (s != null) s.work.post(s::openServer);
        else App.self.startRemote();
    }

    static String status() {
        RemoteService s = self;
        if (s == null) return "stopped";
        return "server=" + (s.server != null) + " host=" + Tls.host(s) + " adb=" + s.helper.adbOn()
                + " helperError=" + s.helper.lastError + " backlight=" + s.vendor.backlight()
                + " sharing=" + s.sharing + " phones=" + App.self.pairing.count() + " inputs=" + s.vendor.inputs();
    }

    @Override public void onCreate() {
        super.onCreate();
        self = this;
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("remote", getString(R.string.app_name),
                NotificationManager.IMPORTANCE_MIN));
        startForeground(1, new Notification.Builder(this, "remote").setSmallIcon(R.drawable.ic_foreground)
                .setContentTitle(getString(R.string.notification)).build());
        HandlerThread t = new HandlerThread("remote");
        t.start();
        work = new Handler(t.getLooper());
        helper = new HelperLink(this);
        Ime.restore(this);
        vendor.bind(this);
        multicast = getSystemService(WifiManager.class).createMulticastLock("remote");
        multicast.acquire();
        work.post(this::openServer);
        // Sharing always starts off. A session that a restart cut short still has its helper: close it properly.
        work.post(() -> { if (helper.alive()) setSharing(false, null); });
        network = new ConnectivityManager.NetworkCallback() {
            @Override public void onLinkPropertiesChanged(Network n, LinkProperties p) { work.post(() -> announce(p)); }
        };
        getSystemService(ConnectivityManager.class).registerNetworkCallback(new NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN).build(), network);
        work.postDelayed(this::tick, 15_000);
    }

    @Override public int onStartCommand(Intent i, int f, int id) { return START_STICKY; }
    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onDestroy() {
        self = null;
        getSystemService(ConnectivityManager.class).unregisterNetworkCallback(network);
        Ime.restore(this);
        if (server != null) server.close();
        if (mdns != null) mdns.close();
        unbindService(vendor);
        multicast.release();
        work.getLooper().quit();
        super.onDestroy();
    }

    private void openServer() {
        if (server != null) server.close();
        server = null;
        if (!Tls.ready(this)) return;
        try {
            server = new Server(this, App.self.pairing, this);
            server.start();
            ConnectivityManager cm = getSystemService(ConnectivityManager.class);
            announce(cm.getLinkProperties(cm.getActiveNetwork()));
        } catch (Exception e) {
            Log.e("PhoneRemote", "server", e);
        }
    }

    private void announce(LinkProperties p) {
        String host = Tls.host(this);
        if (p == null || host == null) return;
        for (LinkAddress a : p.getLinkAddresses()) {
            if (a.getAddress() instanceof Inet4Address && Server.local(a.getAddress())) {
                if (mdns != null) mdns.close();
                mdns = new Mdns(host, (Inet4Address) a.getAddress());
                mdns.start();
                return;
            }
        }
    }

    /** Brings the helper up for something the phone just asked for, and with it ADB. */
    private synchronized boolean demand() {
        lastUse = SystemClock.elapsedRealtime();
        boolean up = helper.alive() || helper.open();
        lastUse = SystemClock.elapsedRealtime();
        return up;
    }

    /** Under the same lock as demand(), so a key can't arrive between the check and the closing. */
    private synchronized void closeIfIdle() {
        if (!sharing && helper.adbOn() && SystemClock.elapsedRealtime() - lastUse > IDLE_MS) helper.closeAdb();
    }

    private void tick() {
        long now = SystemClock.elapsedRealtime();
        if (typingUntil != 0 && now > typingUntil) stopTyping();
        if (sharing) {
            if ("yes".equals(shareState())) shareUntil = now + SHARE_LOST_MS;
            else if (sharing && now > shareUntil) setSharing(false, null);
        }
        closeIfIdle();
        work.postDelayed(this::tick, 15_000);
    }

    private void stopTyping() {
        typingUntil = 0;
        Ime.restore(this);
    }

    private String name() {
        String h = Tls.host(this);
        return h == null ? "tv" : h.replace(".local", "");
    }

    /** Opens sharing for one phone, by the address its paired request came from. */
    private boolean setSharing(boolean on, String phone) {
        if ((on || sharing) && !demand()) return false;
        if (!"ok".equals(helper.send(on ? "share on " + phone + " " + name() : "share off"))) return false;
        sharing = on;
        shareSeen = false;
        if (on) shareCut = false;
        shareUntil = SystemClock.elapsedRealtime() + SHARE_WAIT_MS;
        return true;
    }

    private String shareState() {
        String s = String.valueOf(helper.send("share?"));
        shareSeen = s.equals("yes");
        if (s.equals("cut")) {
            sharing = false;
            shareCut = true;
        }
        return s;
    }

    @Override public JSONObject state() throws JSONException {
        if (typingUntil != 0) typingUntil = SystemClock.elapsedRealtime() + TYPING_MS;
        if (sharing) shareState(); // only then: a page left open must not keep ADB open
        return new JSONObject().put("name", name()).put("cut", shareCut).put("backlight", vendor.backlight())
                .put("sharing", sharing).put("connected", shareSeen)
                .put("field", typingUntil != 0 && Ime.hasField());
    }

    private boolean press(int code) {
        return demand() && "ok".equals(helper.send("key " + code));
    }

    @Override public int act(String name, JSONObject arg, String from) throws JSONException {
        boolean ok;
        switch (name) {
            case "key": {
                int code = Keys.code(arg.getString("key"));
                if (code < 0) return 400;
                ok = press(code);
                break;
            }
            case "input": {
                int n = arg.getInt("hdmi");
                if (n < 1 || n > 4) return 400;
                ok = vendor.setHdmi(n);
                break;
            }
            case "backlight": {
                int v = arg.getInt("value");
                if (v < 5 || v > 100) return 400; // never fully dark: the way back must stay visible
                ok = vendor.setBacklight(v);
                break;
            }
            case "typing": {
                boolean on = arg.getBoolean("on");
                if (on) {
                    ok = Ime.activate(this);
                    typingUntil = SystemClock.elapsedRealtime() + TYPING_MS;
                } else {
                    stopTyping();
                    ok = true;
                }
                break;
            }
            case "text": {
                int del = arg.getInt("del");
                String ins = arg.getString("ins");
                if (del < 0 || del > 1000 || ins.length() > 1000) return 400;
                typingUntil = SystemClock.elapsedRealtime() + TYPING_MS;
                ok = Ime.type(del, ins);
                if (!ok) {
                    ok = true;
                    for (int i = 0; i < Math.min(del, 50) && ok; i++) ok = press(67);
                    if (ok && !ins.isEmpty()) {
                        ok = ins.indexOf('\n') < 0 && demand() && "ok".equals(helper.send("text " + ins));
                    }
                }
                break;
            }
            case "enter":
                ok = Ime.enter() || press(66);
                break;
            case "share":
                ok = setSharing(arg.getBoolean("on"), from);
                break;
            default:
                return 400;
        }
        return ok ? 200 : 409;
    }
}
