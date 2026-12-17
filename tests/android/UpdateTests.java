package cz.zephyr.termux;

import android.app.Activity;
import android.app.Instrumentation;
import android.os.Bundle;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLStreamHandler;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.json.JSONArray;
import org.json.JSONObject;

/** Deterministic transport faults; run only on a disposable emulator. */
public final class UpdateTests extends Instrumentation {
    private Bundle args;
    private byte[] apk;
    private String scenario;
    private static final String BASE = "https://github.com/" + Updates.REPO + "/releases/download/v1.0.2/";
    @Override public void onCreate(Bundle values) { super.onCreate(values); args = values; start(); }
    private void require(boolean value, String message) { if (!value) throw new AssertionError(message); }
    private byte[] bytes(String value) { return value.getBytes(StandardCharsets.UTF_8); }
    private byte[] response(URL url) throws Exception {
        if (url.getPath().endsWith("/releases/latest")) return bytes(new JSONObject()
            .put("tag_name", "v1.0.2").put("assets", new JSONArray()
                .put(new JSONObject().put("name", "zephyr-termux.apk").put("browser_download_url", BASE + "zephyr-termux.apk"))
                .put(new JSONObject().put("name", "SHA256SUMS.txt").put("browser_download_url", BASE + "SHA256SUMS.txt"))).toString());
        if (url.getPath().endsWith("SHA256SUMS.txt")) return bytes(
            (scenario.equals("checksum") ? new String(new char[64]).replace('\0', '0')
                : Updates.hex(MessageDigest.getInstance("SHA-256").digest(apk))) + "  zephyr-termux.apk\n");
        return apk;
    }
    @Override public void onStart() {
        Bundle result = new Bundle();
        try {
            require(args != null && "true".equals(args.getString("isolated")), "An isolated emulator is required");
            require(android.os.Process.myUid() >= 10000, "Ordinary app UID required");
            File fixture = new File(getTargetContext().getExternalFilesDir(null), "previous.apk");
            byte[] previous = new byte[(int) fixture.length()];
            try (FileInputStream input = new FileInputStream(fixture)) {
                int offset = 0, count;
                while (offset < previous.length && (count = input.read(previous, offset, previous.length - offset)) > 0) offset += count;
                require(offset == previous.length && offset > 10000, "Missing previous signed release fixture");
            }
            URL.setURLStreamHandlerFactory(protocol -> !protocol.equals("https") ? null : new URLStreamHandler() {
                @Override protected java.net.URLConnection openConnection(URL url) {
                    return new HttpURLConnection(url) {
                        @Override public void connect() { }
                        @Override public void disconnect() { }
                        @Override public boolean usingProxy() { return false; }
                        @Override public int getResponseCode() { return 200; }
                        @Override public InputStream getInputStream() throws IOException {
                            if (scenario.equals("interrupted") && url.getPath().endsWith(".apk"))
                                return new InputStream() {
                                    int reads;
                                    @Override public int read() throws IOException { throw new IOException("Synthetic interruption"); }
                                    @Override public int read(byte[] buffer, int offset, int length) throws IOException {
                                        if (reads++ > 0) throw new IOException("Synthetic interruption");
                                        int count = Math.min(20, length); System.arraycopy(apk, 0, buffer, offset, count); return count;
                                    }
                                };
                            try { return new ByteArrayInputStream(response(url)); }
                            catch (Exception error) { throw new IOException(error); }
                        }
                    };
                }
            });
            File target = new File(getTargetContext().getFilesDir(), "zephyr.apk");
            require(!target.exists(), "Do not overwrite a pending APK");
            byte[] sentinel = bytes("previous verified download is retained");
            try {
                try (FileOutputStream output = new FileOutputStream(target)) { output.write(sentinel); }
                String[] cases = {"checksum", "interrupted", "invalid-package", "downgrade"};
                int[] messages = {R.string.checksum_mismatch, R.string.network_error, R.string.package_mismatch, R.string.downgrade};
                for (String language : new String[]{"cs", "en"}) {
                    getTargetContext().getSharedPreferences("bridge", 0).edit().putString("language", language).commit();
                    for (int i = 0; i < cases.length; i++) {
                        scenario = cases[i]; apk = scenario.equals("invalid-package") ? bytes("not an APK") : previous;
                        Exception failure = null;
                        try { Updates.download(getTargetContext(), false, (id, values) -> { }); }
                        catch (Exception expected) { failure = expected; }
                        require(failure != null, "Unsafe download accepted: " + scenario);
                        String rendered = AppLanguage.render(getTargetContext(), AppLanguage.error(getTargetContext(), failure));
                        require(rendered.equals(AppLanguage.text(getTargetContext(), messages[i])), "Wrong localized error: " + scenario);
                        require(!new File(target.getPath() + ".part").exists(), "Partial download left behind");
                        require(target.length() == sentinel.length, "Previous download changed");
                        byte[] stored = new byte[sentinel.length];
                        try (FileInputStream input = new FileInputStream(target)) { require(input.read(stored) == stored.length, "Incomplete sentinel"); }
                        require(java.util.Arrays.equals(stored, sentinel), "Previous download overwritten");
                    }
                }
            } finally { target.delete(); }
            result.putString("stream", "PASS: checksum mismatch, interrupted stream, invalid package and downgrade rejected in cs/en; partial files removed, previous download retained. Transport is simulated; APK parsing and certificate checks use Android.");
            finish(Activity.RESULT_OK, result);
        } catch (Throwable error) {
            result.putString("stream", "FAIL: " + error); finish(Activity.RESULT_CANCELED, result);
        }
    }
}
