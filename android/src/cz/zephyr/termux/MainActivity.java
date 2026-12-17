package cz.zephyr.termux;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.provider.Settings;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import org.json.JSONArray;
import org.json.JSONObject;

public final class MainActivity extends Activity {
    private static final String PERMISSION = "com.termux.permission.RUN_COMMAND";
    private static final int INK = Color.rgb(19, 42, 56), TEAL = Color.rgb(0, 112, 101);
    private final Handler handler = new Handler();
    private TextView state, notice, log, versions;
    private Spinner exercises;
    private LinearLayout body;
    private SharedPreferences prefs;
    private final List<Button> commands = new ArrayList<>();
    private final List<String> appNames = new ArrayList<>();
    private boolean active;
    private static final AtomicBoolean downloading = new AtomicBoolean();
    private long lastRequest, lastReceived;
    private String selected = "hello_world";
    private Runnable afterPermission;
    private final Runnable poll = new Runnable() {
        @Override public void run() {
            if (!active) return;
            String message = AppLanguage.notice(MainActivity.this);
            if (!message.isEmpty() && !message.contentEquals(notice.getText())) notice.setText(message);
            renderStatus();
            if (prefs.contains("language") && hasBridge() && System.currentTimeMillis() - lastRequest > 5000) command("status");
            pendingApk();
            handler.postDelayed(this, 1500);
        }
    };

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        prefs = getSharedPreferences("bridge", 0);
        if (saved != null) selected = saved.getString("exercise", "hello_world");
        layout();
        if (!prefs.contains("language")) chooseLanguage(true);
    }
    @Override protected void onSaveInstanceState(Bundle out) {
        selected = selection();
        out.putString("exercise", selected);
        super.onSaveInstanceState(out);
    }
    @Override public void onConfigurationChanged(Configuration config) {
        selected = selection();
        super.onConfigurationChanged(config);
        layout();
        renderStatus();
    }
    @Override protected void onResume() {
        super.onResume();
        active = true;
        handler.post(poll);
        pendingApk();
    }
    @Override protected void onPause() { active = false; handler.removeCallbacks(poll); super.onPause(); }
    private String s(int id, Object... args) { return AppLanguage.text(this, id, args); }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    private TextView text(String value, int size, int color) {
        TextView view = new TextView(this);
        view.setText(value); view.setTextSize(size); view.setTextColor(color);
        view.setPadding(0, dp(5), 0, dp(5));
        return view;
    }
    private void title(String value) {
        TextView label = text(value, 21, INK);
        label.setTypeface(null, Typeface.BOLD);
        label.setPadding(0, dp(24), 0, dp(10));
        if (Build.VERSION.SDK_INT >= 28) label.setAccessibilityHeading(true);
        body.addView(label);
    }
    private GradientDrawable background(int color, int stroke) {
        GradientDrawable result = new GradientDrawable();
        result.setColor(color); result.setCornerRadius(dp(12));
        if (stroke != 0) result.setStroke(dp(3), stroke);
        return result;
    }
    private Button button(String label, Runnable action) {
        Button button = new Button(this);
        button.setText(label); button.setTextSize(16); button.setAllCaps(false);
        button.setMinHeight(dp(56)); button.setPadding(dp(12), dp(10), dp(12), dp(10));
        button.setTextColor(Color.WHITE);
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{-android.R.attr.state_enabled}, background(Color.rgb(104, 122, 127), 0));
        states.addState(new int[]{android.R.attr.state_pressed}, background(INK, Color.rgb(99, 222, 203)));
        states.addState(new int[]{android.R.attr.state_focused}, background(INK, Color.rgb(99, 222, 203)));
        states.addState(new int[]{}, background(TEAL, 0));
        button.setBackground(states);
        button.setOnClickListener(view -> action.run());
        button.setFocusable(true);
        return button;
    }
    private GridLayout grid() {
        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(getResources().getConfiguration().screenWidthDp >= 600 ? 3 : 1);
        body.addView(grid, new LinearLayout.LayoutParams(-1, -2));
        return grid;
    }
    private void add(GridLayout grid, String label, Runnable action, boolean managed) {
        Button button = button(label, action);
        GridLayout.LayoutParams params = new GridLayout.LayoutParams();
        params.width = 0; params.height = -2;
        params.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
        params.setMargins(dp(4), dp(4), dp(4), dp(4));
        grid.addView(button, params);
        if (managed) commands.add(button);
    }

    private void layout() {
        commands.clear(); appNames.clear();
        LinearLayout root = new LinearLayout(this); root.setOrientation(1);
        TextView header = text("ZEPHYR  /  TERMUX", 23, Color.WHITE);
        header.setTypeface(null, Typeface.BOLD); header.setBackgroundColor(INK);
        header.setPadding(dp(24), dp(20), dp(24), dp(18));
        root.addView(header);
        ScrollView scroll = new ScrollView(this); scroll.setFillViewport(true);
        body = new LinearLayout(this); body.setOrientation(1); body.setPadding(dp(20), dp(8), dp(20), dp(32));
        scroll.addView(body); root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        TextView intro = text(s(R.string.intro), 25, INK); intro.setTypeface(null, Typeface.BOLD);
        body.addView(intro);
        body.addView(text(s(R.string.subtitle), 16, INK));
        state = text(s(R.string.ready), 18, TEAL); body.addView(state);
        versions = text("", 14, INK); body.addView(versions);
        notice = text(AppLanguage.notice(this), 16, INK); body.addView(notice);
        body.addView(button(s(R.string.language), () -> chooseLanguage(false)));
        title(s(R.string.getting_started));
        GridLayout setup = grid();
        add(setup, s(R.string.download_termux), () -> download(true), false);
        add(setup, s(R.string.connect_termux), this::bootstrap, false);
        add(setup, s(R.string.allow_commands), () -> permission(() -> command("status")), false);
        body.addView(text(s(R.string.setup_hint), 14, INK));
        title(s(R.string.environment));
        GridLayout environment = grid();
        add(environment, s(R.string.install_repair), () -> permission(() -> command("install")), true);
        add(environment, s(R.string.update_environment), () -> permission(() -> command("update")), true);
        add(environment, s(R.string.backup_exercises), () -> permission(() -> command("backup")), true);
        body.addView(text(s(R.string.requirements), 14, INK));
        title(s(R.string.exercises));
        TextView exerciseLabel = text(s(R.string.selected_exercise), 16, INK); body.addView(exerciseLabel);
        exercises = new Spinner(this); exercises.setId(View.generateViewId()); exerciseLabel.setLabelFor(exercises.getId());
        exercises.setMinimumHeight(dp(56)); exercises.setContentDescription(s(R.string.selected_exercise));
        body.addView(exercises, new LinearLayout.LayoutParams(-1, dp(56)));
        try {
            JSONArray names = new JSONObject(prefs.getString("status", "{}")).optJSONArray("apps");
            setExercises(names == null ? new JSONArray() : names);
        } catch (Exception ignored) { setExercises(new JSONArray()); }
        GridLayout work = grid();
        add(work, s(R.string.build), () -> permission(() -> command("build")), true);
        add(work, s(R.string.run), () -> permission(() -> command("run")), true);
        add(work, s(R.string.edit), () -> permission(() -> command("edit")), true);
        add(work, s(R.string.shell), () -> permission(() -> command("shell")), true);
        add(work, s(R.string.open_termux), this::openTermux, false);
        add(work, s(R.string.refresh), () -> permission(() -> command("status")), false);
        title(s(R.string.updates_help));
        GridLayout more = grid();
        add(more, s(R.string.github_versions), this::checkUpdates, false);
        add(more, s(R.string.update_app), () -> download(false), false);
        add(more, s(R.string.help), this::help, false);
        title(s(R.string.operation_log));
        log = text(s(R.string.no_output), 13, Color.WHITE); log.setTypeface(Typeface.MONOSPACE);
        log.setTextIsSelectable(true); log.setPadding(dp(16), dp(16), dp(16), dp(16)); log.setBackground(background(INK, 0));
        body.addView(log, new LinearLayout.LayoutParams(-1, -2));
        body.addView(text(s(R.string.keyboard_hint), 14, INK));
    }

    private void setExercises(JSONArray names) {
        List<String> next = new ArrayList<>();
        for (int i = 0; i < names.length(); i++) if (names.optString(i).matches("[a-zA-Z0-9_-]+")) next.add(names.optString(i));
        if (next.isEmpty()) next.add("hello_world");
        if (next.equals(appNames)) return;
        appNames.clear(); appNames.addAll(next);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, appNames);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item); exercises.setAdapter(adapter);
        exercises.setSelection(Math.max(0, appNames.indexOf(selected)));
    }
    private String selection() { return exercises != null && exercises.getSelectedItem() != null ? exercises.getSelectedItem().toString() : "hello_world"; }
    private void say(int id, Object... args) {
        prefs.edit().remove("notice").putString("notice_record", AppLanguage.message(this, id, args).toString()).apply();
        if (!isDestroyed()) runOnUiThread(() -> { if (notice != null) notice.setText(AppLanguage.notice(this)); });
    }
    private void chooseLanguage(boolean firstRun) {
        AlertDialog.Builder chooser = new AlertDialog.Builder(this).setTitle(s(R.string.language_title))
            .setSingleChoiceItems(new String[]{s(R.string.language_cs), s(R.string.language_en)}, AppLanguage.code(this).equals("cs") ? 0 : 1,
                (dialog, which) -> {
                    selected = selection();
                    prefs.edit().putString("language", which == 0 ? "cs" : "en").remove("notice").apply();
                    dialog.dismiss();
                    layout();
                    renderStatus();
                    // Keep the structured status so changing language also translates a pending error.
                    pendingApk();
                }).setCancelable(!firstRun);
        if (!firstRun) chooser.setNegativeButton(s(R.string.close), null);
        chooser.show();
    }
    private boolean installed() { return getPackageManager().getLaunchIntentForPackage("com.termux") != null; }
    private boolean hasBridge() { return installed() && checkSelfPermission(PERMISSION) == PackageManager.PERMISSION_GRANTED; }
    private void permission(Runnable action) {
        if (!installed()) { say(R.string.missing_termux_setup); return; }
        if (hasBridge()) action.run();
        else { afterPermission = action; requestPermissions(new String[]{PERMISSION}, 10); }
    }
    @Override public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(request, permissions, results);
        if (request == 10 && results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
            if (afterPermission != null) afterPermission.run();
        } else say(R.string.permission_denied);
        afterPermission = null;
    }
    private void openTermux() {
        Intent launch = getPackageManager().getLaunchIntentForPackage("com.termux");
        if (launch == null) say(R.string.missing_termux); else startActivity(launch);
    }
    private void bootstrap() {
        String tag;
        try { tag = "v" + getPackageManager().getPackageInfo(getPackageName(), 0).versionName; }
        catch (PackageManager.NameNotFoundException error) { say(R.string.version_unavailable); return; }
        if (!tag.matches("v[0-9]+\\.[0-9]+\\.[0-9]+")) { say(R.string.invalid_version); return; }
        String command = "apt-get update && apt-get upgrade -y --with-new-pkgs --no-install-recommends -o Dpkg::Options::=--force-confold && apt-get install -y --no-install-recommends git && "
            + "(test -d \"$HOME/termux-zephyr-android/.git\" || git clone --depth 1 --branch " + tag + " https://github.com/" + Updates.REPO + ".git \"$HOME/termux-zephyr-android\") && "
            + "test \"$(git -C \"$HOME/termux-zephyr-android\" remote get-url origin)\" = 'https://github.com/" + Updates.REPO + ".git' && "
            + "bash \"$HOME/termux-zephyr-android/scripts/termux-bootstrap.sh\"";
        ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText(s(R.string.clipboard_label), command));
        say(R.string.bootstrap_copied);
        new AlertDialog.Builder(this).setTitle(s(R.string.bootstrap_title)).setMessage(s(R.string.bootstrap_message, command))
            .setPositiveButton(s(R.string.open_termux), (dialog, which) -> openTermux()).setNegativeButton(s(R.string.close), null).show();
    }

    private void command(String action) {
        if (!hasBridge()) return;
        // Slow status responses remain valid until completion or a bounded timeout.
        String waiting = prefs.getString("active:" + action, "");
        if (action.equals("status") && prefs.contains("pending:" + waiting)
                && System.currentTimeMillis() - prefs.getLong("status_requested", 0) < 60000) return;
        String token = UUID.randomUUID().toString();
        try {
            boolean interactive = action.equals("run") || action.equals("shell") || action.equals("edit");
            String app = selection();
            if (!app.matches("[a-zA-Z0-9_-]+")) throw new Updates.Failure(R.string.invalid_exercise);
            Intent callback = new Intent(this, ResultReceiver.class);
            callback.setData(Uri.parse("zephyr://result/" + token));
            String previous = prefs.getString("active:" + action, "");
            SharedPreferences.Editor edit = prefs.edit().remove("pending:" + previous).putString("pending:" + token, action).putString("active:" + action, token);
            if (action.equals("status")) edit.putLong("status_requested", System.currentTimeMillis());
            else edit.putString("error", "").remove("error_action");
            edit.apply();
            int flags = PendingIntent.FLAG_ONE_SHOT | PendingIntent.FLAG_CANCEL_CURRENT;
            if (Build.VERSION.SDK_INT >= 31) flags |= PendingIntent.FLAG_MUTABLE;
            PendingIntent pending = PendingIntent.getBroadcast(this, token.hashCode(), callback, flags);
            Intent intent = new Intent("com.termux.RUN_COMMAND");
            intent.setClassName("com.termux", "com.termux.app.RunCommandService");
            intent.putExtra("com.termux.RUN_COMMAND_PATH", "/data/data/com.termux/files/usr/bin/bash");
            intent.putExtra("com.termux.RUN_COMMAND_ARGUMENTS", new String[]{"-lc", "python \"$HOME/termux-zephyr-android/scripts/zephyrctl.py\" " + action + " --app " + app});
            intent.putExtra("com.termux.RUN_COMMAND_BACKGROUND", !interactive);
            intent.putExtra("com.termux.RUN_COMMAND_SESSION_ACTION", "0");
            intent.putExtra("com.termux.RUN_COMMAND_PENDING_INTENT", pending);
            startService(intent);
            lastRequest = System.currentTimeMillis();
            if (!action.equals("status")) say(R.string.command_sent, action);
            // Start the terminal from our visible Activity; no overlay permission is needed.
            if (interactive) openTermux();
        } catch (Exception error) {
            prefs.edit().remove("pending:" + token).remove("active:" + action).apply();
            lastRequest = System.currentTimeMillis();
            say(R.string.bridge_error, AppLanguage.error(this, error));
        }
    }

    private void renderStatus() {
        try {
            JSONObject data = new JSONObject(prefs.getString("status", "{}"));
            boolean busy = data.optBoolean("busy");
            for (Button button : commands) button.setEnabled(!busy);
            String phase = data.optString("phase");
            String heading = busy ? s(R.string.running_action, data.optString("action")) : data.optString("message", s(R.string.waiting));
            state.setText(heading); state.setTextColor(phase.equals("error") || phase.equals("interrupted") ? Color.rgb(163, 48, 35) : TEAL);
            JSONObject env = data.optJSONObject("installed");
            String zephyr = env == null ? "" : env.optString("zephyr");
            versions.setText(s(R.string.versions, getPackageManager().getPackageInfo(getPackageName(), 0).versionName,
                zephyr.isEmpty() ? s(R.string.zephyr_missing) : "Zephyr " + zephyr)
                + (data.has("free_gib") ? s(R.string.free_space, data.optDouble("free_gib")) : ""));
            JSONArray apps = data.optJSONArray("apps");
            if (apps != null) { selected = selection(); setExercises(apps); }
            String output = data.optString("log", s(R.string.no_output));
            if (!output.contentEquals(log.getText())) log.setText(output);
            long received = prefs.getLong("received", 0);
            String error = prefs.getString("error", "");
            if (received > lastReceived) {
                lastReceived = received;
                if (!error.isEmpty()) say(R.string.termux_error, error);
            }
        } catch (Exception error) { say(R.string.status_error, AppLanguage.error(this, error)); }
    }

    private void download(boolean termux) {
        String ready = prefs.getString("ready_apk", "");
        if (ready.equals(termux ? "termux.apk" : "zephyr.apk")) {
            prefs.edit().putBoolean("install_requested", false).apply();
            pendingApk();
            return;
        }
        if (!downloading.compareAndSet(false, true)) { say(R.string.download_busy); return; }
        new Thread(() -> {
            try {
                File apk = Updates.download(getApplicationContext(), termux, this::say);
                prefs.edit().putString("ready_apk", apk.getName()).putBoolean("install_requested", false).apply();
                runOnUiThread(() -> { if (active) pendingApk(); });
            } catch (Exception error) { say(R.string.download_failed, AppLanguage.error(this, error)); }
            finally { downloading.set(false); }
        }, "github-download").start();
    }
    private void pendingApk() {
        if (!prefs.contains("language")) return;
        String ready = prefs.getString("ready_apk", "");
        if (ready.isEmpty()) return;
        if (Build.VERSION.SDK_INT < 26 || getPackageManager().canRequestPackageInstalls()
                || !prefs.getBoolean("install_requested", false)) {
            prefs.edit().putBoolean("install_requested", true).apply();
            installApk(new File(getFilesDir(), ready));
        }
    }
    private void installApk(File apk) {
        try {
            if (Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
                say(R.string.install_permission);
                startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName())));
                return;
            }
            Intent install = new Intent(Intent.ACTION_INSTALL_PACKAGE);
            install.setDataAndType(Uri.parse("content://" + getPackageName() + ".apk/" + apk.getName()), "application/vnd.android.package-archive");
            install.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            prefs.edit().remove("ready_apk").apply();
            startActivity(install);
        } catch (Exception error) { say(R.string.installer_error, AppLanguage.error(this, error)); }
    }
    private void checkUpdates() {
        say(R.string.checking_github);
        new Thread(() -> {
            try {
                JSONObject ours = Updates.release(Updates.REPO), termux = Updates.release("termux/termux-app");
                say(R.string.github_versions_result, ours.getString("tag_name"), termux.getString("tag_name"));
            } catch (Exception error) { say(R.string.update_error, AppLanguage.error(this, error)); }
        }, "github-check").start();
    }
    private void help() {
        new AlertDialog.Builder(this).setTitle(s(R.string.app_name))
            .setMessage(s(R.string.help_text))
            .setPositiveButton(s(R.string.close), null)
            .setNeutralButton(s(R.string.documentation), (dialog, which) -> startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/" + Updates.REPO))))
            .show();
    }
    @Override public boolean onKeyShortcut(int code, KeyEvent event) {
        if (event.isCtrlPressed()) {
            if (code == KeyEvent.KEYCODE_B) { permission(() -> command("build")); return true; }
            if (code == KeyEvent.KEYCODE_R) { permission(() -> command("run")); return true; }
            if (code == KeyEvent.KEYCODE_L) { permission(() -> command("status")); return true; }
        }
        return super.onKeyShortcut(code, event);
    }
    @Override public boolean onKeyDown(int code, KeyEvent event) {
        if (code == KeyEvent.KEYCODE_F1) { help(); return true; }
        return super.onKeyDown(code, event);
    }
}
