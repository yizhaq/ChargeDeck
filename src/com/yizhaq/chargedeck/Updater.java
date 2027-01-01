package com.yizhaq.chargedeck;

import android.app.PendingIntent;
import android.content.*;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.util.Locale;
import org.json.*;

/**
 * Updates from this project's GitHub releases. Reads one public page and downloads one file; sends nothing about the user or the batteries.
 * Android itself refuses the file unless it is the same app, signed with the same key, and not older.
 */
public class Updater extends BroadcastReceiver {
    static final String LATEST = "https://api.github.com/repos/yizhaq/ChargeDeck/releases/latest", FILES = "https://github.com/yizhaq/ChargeDeck/releases/download/";
    static final int MAX = 30000000;
    static MainActivity app;
    static volatile boolean busy, charging;

    static HttpURLConnection open(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setRequestProperty("User-Agent", "ChargeDeck");
        c.setConnectTimeout(10000); c.setReadTimeout(15000); c.setUseCaches(false);
        int r = c.getResponseCode();
        if (r != 200) { c.disconnect(); throw new IOException("http " + r); }
        return c;
    }
    /** v, notes, url, size, sha of the newest release. */
    static JSONObject latest() throws Exception {
        HttpURLConnection c = open(LATEST);
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        try { InputStream in = c.getInputStream(); byte[] x = new byte[16384]; int n; while ((n = in.read(x)) > 0) { b.write(x, 0, n); if (b.size() > 2000000) throw new IOException("too big"); } } finally { c.disconnect(); }
        JSONObject j = new JSONObject(b.toString("UTF-8")), o = new JSONObject();
        JSONArray a = j.getJSONArray("assets");
        for (int i = 0; i < a.length(); i++) {
            JSONObject f = a.getJSONObject(i);
            String url = f.getString("browser_download_url"), sha = f.optString("digest", "");
            if (!f.getString("name").equals("ChargeDeck.apk") || !url.startsWith(FILES)) continue;
            return o.put("v", j.getString("tag_name")).put("notes", j.optString("body", "")).put("url", url).put("size", f.getLong("size")).put("sha", sha.startsWith("sha256:") ? sha.substring(7) : "");
        }
        throw new IOException("no apk");
    }
    static void check(final MainActivity m) {
        app = m;
        new Thread() { public void run() {
            try { JSONObject o = latest(); m.emit("upd", "v", o.getString("v"), "notes", o.getString("notes")); }
            catch (Exception e) { m.emit("upd", "err", String.valueOf(e)); }
        } }.start();
    }

    static boolean allowed(Context c) {
        if (Build.VERSION.SDK_INT < 26) return true;
        try { return (Boolean) PackageManager.class.getMethod("canRequestPackageInstalls").invoke(c.getPackageManager()); } catch (Exception e) { return true; }
    }
    static void allow(MainActivity m) {
        try { m.startActivity(new Intent("android.settings.MANAGE_UNKNOWN_APP_SOURCES", Uri.parse("package:" + m.getPackageName()))); } catch (Exception e) { m.emit("updr", "r", "fail", "m", String.valueOf(e)); }
    }

    static void install(final MainActivity m, final String done) {
        app = m;
        if (!allowed(m)) { m.emit("updr", "r", "allow"); return; }
        if (busy) return;
        busy = true;
        new Thread() { public void run() {
            PackageInstaller pi = m.getPackageManager().getPackageInstaller();
            int id = -1;
            try {
                JSONObject o = latest();
                long size = o.getLong("size");
                if (size < 1000 || size > MAX) throw new IOException("size " + size);
                for (PackageInstaller.SessionInfo s : pi.getMySessions()) try { pi.abandonSession(s.getSessionId()); } catch (Exception e) { }
                PackageInstaller.SessionParams p = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
                p.setAppPackageName(m.getPackageName()); p.setSize(size);
                // Android 12 and newer may let an app update itself without another question
                if (Build.VERSION.SDK_INT >= 31) try { p.getClass().getMethod("setRequireUserAction", int.class).invoke(p, 2); } catch (Exception e) { }
                id = pi.createSession(p);
                PackageInstaller.Session s = pi.openSession(id);
                try {
                    MessageDigest h = MessageDigest.getInstance("SHA-256");
                    HttpURLConnection c = open(o.getString("url"));
                    OutputStream out = s.openWrite("apk", 0, size);
                    long got = 0; int shown = -1;
                    try {
                        InputStream in = c.getInputStream(); byte[] x = new byte[16384]; int n;
                        while ((n = in.read(x)) > 0) {
                            got += n; if (got > size) throw new IOException("longer than announced");
                            out.write(x, 0, n); h.update(x, 0, n);
                            int q = (int) (got * 100 / size); if (q / 5 != shown) { shown = q / 5; m.emit("updr", "r", "get", "p", String.valueOf(q)); }
                        }
                        s.fsync(out);
                    } finally { out.close(); c.disconnect(); }
                    StringBuilder hex = new StringBuilder(); for (byte b : h.digest()) hex.append(String.format(Locale.US, "%02x", b));
                    if (got != size || !o.getString("sha").isEmpty() && !o.getString("sha").equalsIgnoreCase(hex.toString())) throw new IOException("damaged download");
                    if (charging) { m.emit("updr", "r", "charging"); throw new InterruptedException(); }
                    m.getSharedPreferences("upd", 0).edit().putString("done", done).commit();
                    m.emit("updr", "r", "inst");
                    // the system fills in the result, so this one has to be mutable; it names our own receiver
                    PendingIntent r = PendingIntent.getBroadcast(m, id, new Intent(m, Updater.class).setAction("result"), PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? 0x02000000 : 0));
                    s.commit(r.getIntentSender());
                    id = -1;
                } finally { s.close(); }
            } catch (InterruptedException e) {
            } catch (Exception e) { m.emit("updr", "r", "fail", "m", String.valueOf(e)); }
            if (id >= 0) try { pi.abandonSession(id); } catch (Exception e) { }
            busy = false;
        } }.start();
    }

    @Override public void onReceive(Context c, Intent i) {
        SharedPreferences sp = c.getSharedPreferences("upd", 0);
        if (Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction())) { // the update closed the app: offer the way back
            String done = sp.getString("done", "");
            sp.edit().remove("done").commit();
            if (!done.isEmpty()) KeepAlive.alert(c, 99, done);
            return;
        }
        int st = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        MainActivity m = app;
        if (st == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent ask = i.getParcelableExtra(Intent.EXTRA_INTENT);
            try { if (m != null && !m.isDestroyed()) m.startActivity(ask); else c.startActivity(ask.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (Exception e) { st = PackageInstaller.STATUS_FAILURE; }
            if (st == PackageInstaller.STATUS_PENDING_USER_ACTION) return;
        }
        if (st == PackageInstaller.STATUS_SUCCESS) return;
        sp.edit().remove("done").commit();
        if (m != null) m.emit("updr", "r", st == PackageInstaller.STATUS_FAILURE_ABORTED ? "cancel" : "fail", "m", st + " " + i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE));
    }
}
