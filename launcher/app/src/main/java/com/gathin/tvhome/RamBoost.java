package com.gathin.tvhome;

import android.app.ActivityManager;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Low-RAM background media reaper and 1-tap RAM & cache boost helper.
 * Never constructs a Looper Handler at class load time so plain JVM unit tests stay safe.
 */
final class RamBoost {

    static final long DELAYED_KILL_MS = 900L;

    /** Result of a 1-tap RAM boost pass. */
    static final class Result {
        final long afterFreeMb;
        final long deltaMb;
        final int killedCount;

        Result(long afterFreeMb, long deltaMb, int killedCount) {
            this.afterFreeMb = afterFreeMb;
            this.deltaMb = deltaMb;
            this.killedCount = killedCount;
        }
    }

    private static final Map<String, Runnable> PENDING_KILLS = new HashMap<>();
    private static Handler mainHandler;

    private RamBoost() {
    }

    /**
     * Kills background heavy media packages (except {@code keepPkg}, protected system apps, and self),
     * clears internal cache files under {@code ctx.getCacheDir()}, and reports resulting free RAM.
     */
    static Result boost(Context ctx, String keepPkg) {
        long beforeMb = Math.max(0L, MemInfo.availableMb());
        if (ctx == null) {
            return new Result(beforeMb, 0L, 0);
        }
        String launcherPkg = ctx.getPackageName();
        List<String> targets = boostTargets(keepPkg, launcherPkg);
        ActivityManager am = ctx.getSystemService(ActivityManager.class);
        Set<String> beforeRunning = runningPackages(am);
        if (am != null) {
            for (String pkg : targets) {
                killPackage(am, pkg);
            }
        }
        clearInternalCache(ctx.getCacheDir());
        long afterMb = Math.max(0L, MemInfo.availableMb());
        int killed = computeKilledCount(targets, beforeRunning, launcherPkg);
        return new Result(afterMb, Math.max(0L, afterMb - beforeMb), killed);
    }

    /** Runs {@link #boost(Context, String)} and displays the summary toast. */
    static Result boostAndToast(Context ctx, String keepPkg) {
        Result result = boost(ctx, keepPkg);
        if (ctx != null) {
            Toast.makeText(ctx,
                    ctx.getString(R.string.ram_boost_done,
                            result.killedCount, result.afterFreeMb, result.deltaMb),
                    Toast.LENGTH_SHORT).show();
        }
        return result;
    }

    /**
     * Reaps {@code previousMediaPkg} immediately when switching to {@code nextPkg} and schedules one
     * follow-up kill at {@link #DELAYED_KILL_MS} once Android moves the outgoing task into cached state.
     */
    static void killPreviousMediaDelayed(Context ctx, String previousMediaPkg, String nextPkg) {
        if (ctx == null) return;
        List<String> targets = SingleAppPolicy.targetsToKillOnTarget(
                previousMediaPkg, nextPkg, ctx.getPackageName());
        if (targets.isEmpty()) return;
        Context appCtx = ctx.getApplicationContext() != null ? ctx.getApplicationContext() : ctx;
        ActivityManager am = appCtx.getSystemService(ActivityManager.class);
        Handler handler = getMainHandler();
        for (String pkg : targets) {
            if (am != null) killPackage(am, pkg);
            scheduleDelayedKill(handler, appCtx, pkg);
        }
    }

    /** Returns heavy media packages eligible to be trimmed during a manual boost. */
    static List<String> boostTargets(String keepPkg, String launcherPkg) {
        List<String> targets = new ArrayList<>();
        for (String pkg : SingleAppPolicy.DEFAULT_HEAVY_MEDIA) {
            if (pkg.equals(keepPkg) || pkg.equals(launcherPkg)
                    || SingleAppPolicy.PROTECTED_SYSTEM.contains(pkg)) {
                continue;
            }
            targets.add(pkg);
        }
        return targets.isEmpty() ? Collections.emptyList() : Collections.unmodifiableList(targets);
    }

    /**
     * Counts targeted packages present in {@code beforeRunning} when non-launcher processes are visible;
     * when Android restricts {@code getRunningAppProcesses()} to self, falls back to {@code targets.size()}.
     */
    static int computeKilledCount(
            List<String> targets, Set<String> beforeRunning, String launcherPkg) {
        if (targets == null || targets.isEmpty()) return 0;
        boolean seesOtherApps = false;
        if (beforeRunning != null) {
            for (String pkg : beforeRunning) {
                if (pkg != null && !pkg.isEmpty() && !pkg.equals(launcherPkg)) {
                    seesOtherApps = true;
                    break;
                }
            }
        }
        if (!seesOtherApps) return targets.size();
        int count = 0;
        for (String pkg : targets) {
            if (beforeRunning.contains(pkg)) count++;
        }
        return count;
    }

    /** Deletes all children inside {@code cacheDir} without deleting {@code cacheDir} itself. */
    static boolean clearInternalCache(File cacheDir) {
        if (cacheDir == null || !cacheDir.exists() || !cacheDir.isDirectory()) return false;
        File[] children = cacheDir.listFiles();
        if (children == null) return true;
        boolean ok = true;
        for (File child : children) {
            if (!deleteRecursively(child)) ok = false;
        }
        return ok;
    }

    private static boolean deleteRecursively(File file) {
        if (file == null) return true;
        if (file.isDirectory() && !Files.isSymbolicLink(file.toPath())) {
            File[] children = file.listFiles();
            if (children != null) {
                for (File child : children) {
                    deleteRecursively(child);
                }
            }
        }
        return file.delete();
    }

    private static Set<String> runningPackages(ActivityManager am) {
        if (am == null) return Collections.emptySet();
        List<ActivityManager.RunningAppProcessInfo> procs;
        try {
            procs = am.getRunningAppProcesses();
        } catch (RuntimeException ignored) {
            return Collections.emptySet();
        }
        if (procs == null || procs.isEmpty()) return Collections.emptySet();
        Set<String> pkgs = new HashSet<>();
        for (ActivityManager.RunningAppProcessInfo proc : procs) {
            if (proc == null) continue;
            if (proc.pkgList != null) {
                Collections.addAll(pkgs, proc.pkgList);
            } else if (proc.processName != null) {
                pkgs.add(proc.processName);
            }
        }
        return pkgs;
    }

    private static void killPackage(ActivityManager am, String pkg) {
        try {
            am.killBackgroundProcesses(pkg);
        } catch (RuntimeException ignored) {
        }
    }

    private static synchronized Handler getMainHandler() {
        if (mainHandler == null) {
            mainHandler = new Handler(Looper.getMainLooper());
        }
        return mainHandler;
    }

    private static void scheduleDelayedKill(Handler handler, Context appCtx, String pkg) {
        synchronized (PENDING_KILLS) {
            Runnable existing = PENDING_KILLS.remove(pkg);
            if (existing != null) handler.removeCallbacks(existing);
            final Runnable[] ref = new Runnable[1];
            ref[0] = () -> {
                synchronized (PENDING_KILLS) {
                    if (PENDING_KILLS.get(pkg) == ref[0]) {
                        PENDING_KILLS.remove(pkg);
                    }
                }
                ActivityManager am = appCtx.getSystemService(ActivityManager.class);
                if (am != null) killPackage(am, pkg);
            };
            PENDING_KILLS.put(pkg, ref[0]);
            handler.postDelayed(ref[0], DELAYED_KILL_MS);
        }
    }
}
