package cz.zephyr.termux;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.TextView;
import java.io.File;
import java.io.FileOutputStream;

/** Run only with -e isolated true on a disposable emulator profile. */
public final class LanguageTests extends Instrumentation {
    private Bundle args;
    private Activity activity;
    private SharedPreferences prefs;
    @Override public void onCreate(Bundle values) { super.onCreate(values); args = values; start(); }
    private void require(boolean value, String message) { if (!value) throw new AssertionError(message); }
    private void launch() {
        activity = startActivitySync(new Intent(Intent.ACTION_MAIN)
            .setClassName("cz.zephyr.termux", "cz.zephyr.termux.MainActivity")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        waitForIdleSync();
    }
    private View find(View view, String text) {
        if (view instanceof TextView && ((TextView) view).getText().toString().contains(text)) return view;
        if (view instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++) {
            View child = find(((ViewGroup) view).getChildAt(i), text);
            if (child != null) return child;
        }
        return null;
    }
    private void visible(String text) {
        runOnMainSync(() -> require(find(activity.getWindow().getDecorView(), text) != null, "Missing UI text: " + text));
    }
    private void click(String text) {
        runOnMainSync(() -> {
            View view = find(activity.getWindow().getDecorView(), text);
            require(view instanceof Button, "Missing button: " + text); view.performClick();
        });
        waitForIdleSync();
    }
    private void choose(String label) {
        SystemClock.sleep(300);
        AccessibilityNodeInfo window = null;
        for (int i = 0; i < 30 && window == null; i++) {
            window = getUiAutomation().getRootInActiveWindow();
            if (window == null) SystemClock.sleep(200);
        }
        require(window != null, "Missing language dialog");
        java.util.List<AccessibilityNodeInfo> nodes = window.findAccessibilityNodeInfosByText(label);
        require(!nodes.isEmpty(), "Missing language option: " + label);
        android.graphics.Rect bounds = new android.graphics.Rect();
        nodes.get(0).getBoundsInScreen(bounds);
        long time = SystemClock.uptimeMillis();
        android.view.MotionEvent down = android.view.MotionEvent.obtain(time, time,
            android.view.MotionEvent.ACTION_DOWN, bounds.centerX(), bounds.centerY(), 0);
        android.view.MotionEvent up = android.view.MotionEvent.obtain(time, time + 50,
            android.view.MotionEvent.ACTION_UP, bounds.centerX(), bounds.centerY(), 0);
        down.setSource(android.view.InputDevice.SOURCE_TOUCHSCREEN);
        up.setSource(android.view.InputDevice.SOURCE_TOUCHSCREEN);
        sendPointerSync(down); sendPointerSync(up); down.recycle(); up.recycle();
        SystemClock.sleep(300); waitForIdleSync();
    }
    private void restart() {
        runOnMainSync(() -> activity.finish());
        waitForIdleSync(); launch();
    }
    private void capture(String name) throws Exception {
        SystemClock.sleep(800);
        File path = new File(getTargetContext().getExternalFilesDir(null), name + ".png");
        try (FileOutputStream stream = new FileOutputStream(path)) {
            getUiAutomation().takeScreenshot().compress(Bitmap.CompressFormat.PNG, 100, stream);
        }
    }
    private void checkLayout(View view) {
        if (view instanceof TextView) {
            TextView label = (TextView) view;
            android.text.Layout layout = label.getLayout();
            if (layout != null && label.getVisibility() == View.VISIBLE) {
                for (int line = 0; line < layout.getLineCount(); line++)
                    require(layout.getEllipsisCount(line) == 0, "Truncated label: " + label.getText());
                require(layout.getHeight() <= label.getHeight() - label.getCompoundPaddingTop()
                    - label.getCompoundPaddingBottom() + 2, "Clipped label: " + label.getText());
            }
        }
        if (view instanceof Button)
            require(view.getHeight() >= 48 * activity.getResources().getDisplayMetrics().density, "Small touch target");
        if (view instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++)
            checkLayout(((ViewGroup) view).getChildAt(i));
    }
    @Override public void onStart() {
        Bundle result = new Bundle();
        try {
            require(args != null && "true".equals(args.getString("isolated")), "An isolated emulator is required");
            require(android.os.Process.myUid() >= 10000, "Must run as an ordinary Android app UID");
            getUiAutomation();
            android.accessibilityservice.AccessibilityServiceInfo service = getUiAutomation().getServiceInfo();
            service.flags |= android.accessibilityservice.AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS;
            getUiAutomation().setServiceInfo(service);
            prefs = getTargetContext().getSharedPreferences("bridge", 0);
            String operation = args.getString("operation", "languages");
            if (operation.equals("prepare-migration")) {
                prefs.edit().clear().putString("notice", "První spuštění: dokončete kroky 1–3 níže.")
                    .putString("status", "{\"apps\":[\"hello_world\",\"my_exercise\"],\"log\":\"DEMO: keep this protocol value\"}")
                    .putString("migration_marker", "synthetic-kept").commit();
                result.putString("stream", "PASS: synthetic legacy profile prepared.");
                finish(Activity.RESULT_OK, result); return;
            }
            if (operation.equals("languages") || operation.equals("migration")) {
                if (operation.equals("languages")) prefs.edit().clear().commit();
                else require("synthetic-kept".equals(prefs.getString("migration_marker", "")), "Upgrade lost stored data");
                launch(); choose("Čeština"); visible("Zephyr na tabletu");
                require("cs".equals(prefs.getString("language", "")), "Czech choice not saved");
                click("Jazyk rozhraní"); choose("English"); visible("Zephyr on your tablet");
                require("en".equals(prefs.getString("language", "")), "English choice not saved");
                restart(); visible("Interface language"); visible("Zephyr on your tablet");
                if (operation.equals("migration")) {
                    require(prefs.getString("status", "").contains("my_exercise"), "Upgrade translated or lost exercise name");
                    visible("DEMO: keep this protocol value");
                }
                // Nested updater errors are stored as keys so a language change translates them too.
                prefs.edit().putString("notice_record", AppLanguage.message(getTargetContext(), R.string.download_failed,
                    AppLanguage.message(getTargetContext(), R.string.checksum_mismatch)).toString()).commit();
                restart(); visible("SHA-256 does not match");
                click("Interface language"); choose("Čeština"); visible("Kontrolní součet SHA-256 nesouhlasí");
                restart(); visible("Jazyk rozhraní");
            } else {
                String language = args.getString("language", "en");
                if (!operation.equals("persisted"))
                    prefs.edit().putString("language", language).remove("notice_record").commit();
                else require(language.equals(prefs.getString("language", "")), "Process restart lost the language");
                launch();
                if (operation.equals("missing-termux")) {
                    require(getTargetContext().getPackageManager().getLaunchIntentForPackage("com.termux") == null, "Termux must be absent");
                    click(AppLanguage.text(getTargetContext(), R.string.allow_commands));
                    visible(language.equals("cs") ? "Nejprve nainstalujte" : "First install and open Termux");
                } else if (operation.equals("denied-permission")) {
                    require(getTargetContext().getPackageManager().getLaunchIntentForPackage("com.termux") != null, "Termux must be installed");
                    click(AppLanguage.text(getTargetContext(), R.string.allow_commands));
                    java.util.List<AccessibilityNodeInfo> deny = new java.util.ArrayList<>();
                    for (int i = 0; i < 30 && deny.isEmpty(); i++) {
                        SystemClock.sleep(200);
                        AccessibilityNodeInfo window = getUiAutomation().getRootInActiveWindow();
                        if (window != null) deny = window.findAccessibilityNodeInfosByViewId("com.android.permissioncontroller:id/permission_deny_button");
                    }
                    require(!deny.isEmpty(), "Permission denial button missing");
                    require(deny.get(0).performAction(AccessibilityNodeInfo.ACTION_CLICK), "Cannot deny permission");
                    SystemClock.sleep(400); waitForIdleSync();
                    visible(language.equals("cs") ? "Povolte v informacích" : "Allow the permission to run");
                } else if (operation.equals("offline")) {
                    click(language.equals("cs") ? "Verze na GitHubu" : "Versions on GitHub");
                    boolean done = false;
                    for (int i = 0; i < 75; i++) {
                        if (AppLanguage.notice(getTargetContext()).contains(language.equals("cs") ? "Připojení se nezdařilo" : "Connection failed")) { done = true; break; }
                        SystemClock.sleep(1000);
                    }
                    require(done, "Missing localized offline error");
                    visible(language.equals("cs") ? "Připojení se nezdařilo" : "Connection failed");
                } else if (operation.equals("layout")) {
                    runOnMainSync(() -> checkLayout(activity.getWindow().getDecorView()));
                    capture("dashboard-" + language);
                    android.graphics.drawable.Drawable icon = getTargetContext().getPackageManager()
                        .getApplicationIcon("cz.zephyr.termux");
                    if (android.os.Build.VERSION.SDK_INT >= 26)
                        require(icon instanceof android.graphics.drawable.AdaptiveIconDrawable, "Launcher icon is not adaptive");
                    Bitmap iconBitmap = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888);
                    icon.setBounds(0, 0, 256, 256);
                    icon.draw(new android.graphics.Canvas(iconBitmap));
                    try (FileOutputStream stream = new FileOutputStream(
                            new File(getTargetContext().getExternalFilesDir(null), "launcher-icon.png"))) {
                        iconBitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
                    }
                    click(language.equals("cs") ? "Nápověda" : "Help");
                    capture("help-" + language);
                } else if (operation.equals("persisted")) {
                    visible(language.equals("cs") ? "Jazyk rozhraní" : "Interface language");
                } else throw new AssertionError("Unknown operation");
            }
            result.putString("stream", "PASS: " + operation + "; locale=" + prefs.getString("language", "") + "; ordinary app UID.");
            finish(Activity.RESULT_OK, result);
        } catch (Throwable error) {
            result.putString("stream", "FAIL: " + error.toString()); finish(Activity.RESULT_CANCELED, result);
        }
    }
}
