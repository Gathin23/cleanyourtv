package com.lionlev.tv.capacity;
import android.accessibilityservice.AccessibilityService;
import android.view.accessibility.*;
import android.content.*;
import android.os.*;
import android.provider.Settings;
import android.widget.Toast;
import java.util.*;

public final class StopAssistant extends AccessibilityService {
    private static final String SETTINGS="com.android.tv.settings";
    static StopAssistant active;
    private java.lang.ref.WeakReference<android.app.Activity> owner;
    private int settingsWindow = -1;
    static boolean ready(Context context) {
        return active != null && context.getSharedPreferences("cleanup", MODE_PRIVATE)
                .getBoolean("assist", false);
    }
    final Handler timer=new Handler(Looper.getMainLooper());
    final ArrayDeque<String> queue=new ArrayDeque<>();
    String target,label;
    int step,done;
    long limit;
    @Override protected void onServiceConnected(){active=this;}
    @Override public boolean onUnbind(Intent intent) {
        cancel();
        active = null;
        return super.onUnbind(intent);
    }
    @Override public void onDestroy(){timer.removeCallbacksAndMessages(null);active=null;super.onDestroy();}
    @Override public void onInterrupt(){cancel();}
    @Override public void onAccessibilityEvent(AccessibilityEvent event){} // Never initiate from events.
    void cancel(){timer.removeCallbacksAndMessages(null);queue.clear();target=null;}
    void message(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    void start(android.app.Activity screen, List<String> names){
        if(target!=null || names.isEmpty() || !ready(this) || screen.isFinishing())return;
        owner = new java.lang.ref.WeakReference<>(screen);
        done=0;queue.clear();queue.addAll(names);next();
    }
    void next(){
        if(queue.isEmpty()){message(getString(R.string.stop_count, done));cancel();return;}
        target=queue.remove();step=0;limit=SystemClock.elapsedRealtime()+6500;
        try{
            if (!ready(this) || !AppCleanup.safeTarget(this, target)) { fail(); return; }
            android.content.pm.ApplicationInfo settings = getPackageManager().getApplicationInfo(SETTINGS, 0);
            if ((settings.flags & android.content.pm.ApplicationInfo.FLAG_SYSTEM) == 0) { fail(); return; }
            label=getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(target,0)).toString();
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:"+target))
                .setClassName(SETTINGS,SETTINGS+".device.apps.AppManagementActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_MULTIPLE_TASK | Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS));
            timer.postDelayed(this::check,350);
        }catch(Exception e){fail();}
    }
    void fail(){cancel();message(getString(R.string.stop_cancelled));}
    AccessibilityNodeInfo exact(AccessibilityNodeInfo root,String text){
        for(AccessibilityNodeInfo n:root.findAccessibilityNodeInfosByText(text))
            if(text.contentEquals(n.getText()==null?"":n.getText()) && n.isVisibleToUser() && SETTINGS.contentEquals(n.getPackageName()))return n;
        return null;
    }
    boolean click(AccessibilityNodeInfo node){
        for(int i=0;i<4 && node!=null;i++,node=node.getParent())
            if(SETTINGS.contentEquals(node.getPackageName()) && node.isClickable() && node.isEnabled() && node.isVisibleToUser())
                return node.performAction(AccessibilityNodeInfo.ACTION_CLICK);
        return false;
    }
    void check(){
        if(target==null)return;
        android.app.Activity screen = owner.get();
        if (!ready(this) || SystemClock.elapsedRealtime() > limit || screen == null
                || screen.isFinishing() || screen.isDestroyed()) {
            fail(); return;
        }
        try{
            AccessibilityNodeInfo r=getRootInActiveWindow();
            if(r!=null && SETTINGS.contentEquals(r.getPackageName())){
                AccessibilityNodeInfo force=exact(r,"Force stop");
                boolean details=exact(r,target)!=null && exact(r,label)!=null;
                if (step == 0 && details && force == null && stopped()) {
                    leave(false); return;
                }
                if (step == 2 && details && (force == null || !force.isEnabled())
                        && stopped()) { leave(true); return; }
                boolean page=details && force!=null;
                if(step==0 && page){
                    if(!force.isEnabled()){if(stopped())leave(false);else fail();return;}
                    settingsWindow = r.getWindowId();
                    if (AppCleanup.safeTarget(this, target) && click(force)) step=1;
                 } else if (step == 1 && StopConfirmation.matches(settingsWindow, r.getWindowId(),
                        force != null, exact(r, label) != null, exact(r, "Cancel") != null,
                        exact(r, "If you force-stop an app, it may misbehave.") != null,
                        exact(r, target) != null)) {
                    if (!AppCleanup.safeTarget(this, target)) { fail(); return; }
                    if(click(exact(r,"OK")))step=2;
                }
            }else if(step!=0){fail();return;}
            timer.postDelayed(this::check,170);
        }catch(RuntimeException e){fail();}
    }
    private boolean stopped() {
        try {
            return (getPackageManager().getApplicationInfo(target, 0).flags
                    & android.content.pm.ApplicationInfo.FLAG_STOPPED) != 0;
        } catch (android.content.pm.PackageManager.NameNotFoundException missing) {
            return false;
        }
    }

    void leave(boolean stopped){
        if(stopped)done++;
        if(!performGlobalAction(GLOBAL_ACTION_BACK)){fail();return;}
        limit=SystemClock.elapsedRealtime()+4000;
        timer.postDelayed(this::afterBack,350);
    }
    void afterBack(){
        if(queue.isEmpty()){next();return;}
        android.app.Activity screen=owner.get();
        if(screen!=null && screen.hasWindowFocus()){next();return;}
        if(SystemClock.elapsedRealtime()>limit){fail();return;}
        timer.postDelayed(this::afterBack,160);
    }
}
