package dev.local.ytskiptap;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewTreeObserver;

import java.util.IdentityHashMap;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public final class Entry implements IXposedHookLoadPackage {
    static final String YOUTUBE = "com.google.android.youtube";
    private static final String TAG = "[YTSkipTap] ";

    @Override public void handleLoadPackage(XC_LoadPackage.LoadPackageParam p) {
        if (!YOUTUBE.equals(p.packageName) || !YOUTUBE.equals(p.processName)) return;
        XposedHelpers.findAndHookMethod(Application.class, "attach", Context.class,
                new XC_MethodHook() {
                    @Override protected void afterHookedMethod(MethodHookParam param) {
                        Application app = (Application) param.thisObject;
                        if (!YOUTUBE.equals(app.getPackageName())) return;
                        app.registerActivityLifecycleCallbacks(new Lifecycle());
                        XposedBridge.log(TAG + "active");
                    }
                });
    }

    private static final class Lifecycle implements Application.ActivityLifecycleCallbacks {
        private final IdentityHashMap<Activity, Watcher> active = new IdentityHashMap<>();

        @Override public void onActivityResumed(Activity activity) {
            if (active.containsKey(activity)) return;
            try {
                Watcher watcher = new Watcher(activity);
                active.put(activity, watcher);
                watcher.start();
            } catch (RuntimeException e) {
                XposedBridge.log(TAG + "start: " + e.getClass().getSimpleName());
            }
        }
        @Override public void onActivityPaused(Activity activity) {
            Watcher watcher = active.remove(activity);
            if (watcher != null) watcher.stop();
        }
        @Override public void onActivityDestroyed(Activity a) { onActivityPaused(a); }
        @Override public void onActivityStopped(Activity a) { onActivityPaused(a); }
        @Override public void onActivityCreated(Activity a, Bundle b) {}
        @Override public void onActivityStarted(Activity a) {}
        @Override public void onActivitySaveInstanceState(Activity a, Bundle b) {}
    }

    private static final class Watcher implements Runnable, ViewTreeObserver.OnGlobalLayoutListener {
        private final Activity activity;
        private final View root;
        private final ViewDetector detector;
        private final Handler main = new Handler(Looper.getMainLooper());
        private boolean running;
        private boolean expedited;
        private boolean reportedError;
        private long lastCheck;

        Watcher(Activity activity) {
            this.activity = activity;
            root = activity.getWindow().getDecorView();
            detector = new ViewDetector(activity.getResources());
        }

        void start() {
            running = true;
            root.getViewTreeObserver().addOnGlobalLayoutListener(this);
            main.post(this);
        }

        void stop() {
            running = false;
            main.removeCallbacks(this);
            ViewTreeObserver observer = root.getViewTreeObserver();
            if (observer.isAlive()) observer.removeOnGlobalLayoutListener(this);
        }

        @Override public void onGlobalLayout() {
            if (!running || expedited || !root.hasWindowFocus()) return;
            // Run after layout, coalescing repeated events during animations.
            expedited = true;
            main.removeCallbacks(this);
            main.postAtTime(this, lastCheck + 150);
        }

        @Override public void run() {
            if (!running) return;
            expedited = false;
            lastCheck = SystemClock.uptimeMillis();
            try {
                if (!activity.isFinishing() && !activity.isDestroyed()
                        && !activity.isInPictureInPictureMode() && root.hasWindowFocus()
                        && root.getWindowVisibility() == View.VISIBLE
                        && detector.check(root, lastCheck)) {
                    XposedBridge.log(TAG + "skip clicked");
                }
            } catch (RuntimeException e) {
                if (!reportedError) {
                    reportedError = true;
                    XposedBridge.log(TAG + "scan: " + e.getClass().getSimpleName());
                }
            }
            // A button can become enabled without causing a new layout.
            if (running && !expedited) main.postDelayed(this, 400);
        }
    }
}
