package home.phoneremote;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.IBinder;
import android.util.Log;

import java.util.ArrayList;
import java.util.List;

/**
 * Backlight and inputs through the TV maker's own service (CVTE boards). Its classes come from the system
 * library named in the manifest, so they are reached by reflection and simply missing on other TVs.
 */
final class Vendor implements ServiceConnection {
    private static final String PKG = "com.cvte.tv.api.impl", AIDL = "com.cvte.tv.api.aidl.";
    private volatile Object api;

    void bind(Context c) {
        try {
            c.bindService(new Intent("com.cvte.tv.api.TV_API_SERVICE")
                    .setClassName(PKG, "com.cvte.tv.api.TvApiService"), this, Context.BIND_AUTO_CREATE);
        } catch (SecurityException e) {
            Log.w("PhoneRemote", "vendor service refused", e);
        }
    }

    @Override public void onServiceConnected(ComponentName n, IBinder b) {
        try {
            api = Class.forName(AIDL + "ITvApiManager$Stub").getMethod("asInterface", IBinder.class).invoke(null, b);
        } catch (ReflectiveOperationException | LinkageError e) {
            Log.w("PhoneRemote", "no vendor library", e);
        }
    }

    @Override public void onServiceDisconnected(ComponentName n) { api = null; }

    /** Calls a method of one of the service's parts through its public interface. */
    private Object call(String part, String method, Class<?>[] types, Object... args) throws ReflectiveOperationException {
        Object a = api;
        if (a == null) throw new ReflectiveOperationException("not connected");
        Object p = Class.forName(AIDL + "ITvApiManager").getMethod("getTVApi" + part).invoke(a);
        return Class.forName(AIDL + "ITVApi" + part + "Aidl").getMethod(method, types).invoke(p, args);
    }

    /** 0 to 100, or -1 when this TV has no such control. */
    int backlight() {
        try {
            return (Integer) call("SystemBacklight", "eventSystemBacklightDimmingPWMGetDuty", new Class<?>[0]);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return -1;
        }
    }

    boolean setBacklight(int percent) {
        try {
            call("SystemBacklight", "eventSystemBacklightDimmingPWMSetDuty", new Class<?>[]{int.class}, percent);
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            Log.w("PhoneRemote", "backlight", e);
            return false;
        }
    }

    /** Ids of the HDMI inputs, in the TV's own order: HDMI 1 first. */
    private List<Object> hdmi() throws ReflectiveOperationException {
        List<Object> out = new ArrayList<>();
        List<?> all = (List<?>) call("SystemInputSource", "eventSystemInputSourceGetList", new Class<?>[0]);
        for (Object e : all) {
            Object cat = e.getClass().getField("category").get(e);
            if (String.valueOf(cat).equals("INPUTSOURCE_HDMI")) out.add(e);
        }
        out.sort((a, b) -> name(a).compareTo(name(b)));
        return out;
    }

    private static String name(Object e) {
        try {
            return String.valueOf(e.getClass().getField("name").get(e));
        } catch (ReflectiveOperationException x) {
            return "";
        }
    }

    boolean setHdmi(int number) {
        try {
            List<Object> l = hdmi();
            if (number < 1 || number > l.size()) return false;
            Object e = l.get(number - 1);
            call("SystemInputSource", "eventSystemInputSourceSetInputSource", new Class<?>[]{int.class},
                    e.getClass().getField("id").get(e));
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            Log.w("PhoneRemote", "input", e);
            return false;
        }
    }

    /** For status: what the service calls its inputs. */
    String inputs() {
        try {
            StringBuilder s = new StringBuilder();
            for (Object e : (List<?>) call("SystemInputSource", "eventSystemInputSourceGetList", new Class<?>[0])) {
                s.append(e.getClass().getField("id").get(e)).append('=').append(name(e)).append('/')
                        .append(e.getClass().getField("category").get(e)).append('/')
                        .append(e.getClass().getField("status").get(e)).append(' ');
            }
            return s.toString();
        } catch (ReflectiveOperationException | RuntimeException e) {
            return String.valueOf(e.getCause() == null ? e : e.getCause());
        }
    }
}
