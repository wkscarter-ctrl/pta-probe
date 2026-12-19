package com.probe.pta;

import android.app.Activity;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.media.MediaCodecInfo;
import android.media.MediaCodecList;
import android.os.Build;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {
    private TextView out;
    private String report = "";

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        Button run = new Button(this);
        run.setText("重新掃描");
        Button save = new Button(this);
        save.setText("存到隨身碟");
        bar.addView(run);
        bar.addView(save);
        root.addView(bar);
        ScrollView sv = new ScrollView(this);
        out = new TextView(this);
        out.setTextSize(14);
        out.setPadding(16, 8, 16, 8);
        sv.addView(out);
        root.addView(sv);
        setContentView(root);

        run.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { scan(); }
        });
        save.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { saveReport(); }
        });
        scan();
    }

    private void scan() {
        StringBuilder s = new StringBuilder();
        try { s.append(basic()); } catch (Throwable t) { s.append("basic error: ").append(t).append("\n"); }
        try { s.append(codecs()); } catch (Throwable t) { s.append("codec error: ").append(t).append("\n"); }
        try { s.append(packages()); } catch (Throwable t) { s.append("pkg error: ").append(t).append("\n"); }
        try { s.append(props()); } catch (Throwable t) { s.append("prop error: ").append(t).append("\n"); }
        try { s.append(file("/proc/cpuinfo", 40)); } catch (Throwable t) { }
        try { s.append(file("/proc/version", 5)); } catch (Throwable t) { }
        try { s.append(file("/proc/meminfo", 4)); } catch (Throwable t) { }
        try { s.append(mounts()); } catch (Throwable t) { }
        report = s.toString();
        out.setText(report);
    }

    private String basic() {
        StringBuilder s = new StringBuilder("== BASIC ==\n");
        s.append("Android ").append(Build.VERSION.RELEASE).append(" (API ").append(Build.VERSION.SDK_INT).append(")\n");
        s.append("MODEL ").append(Build.MODEL).append("\n");
        s.append("BRAND ").append(Build.BRAND).append("\n");
        s.append("DEVICE ").append(Build.DEVICE).append("\n");
        s.append("BOARD ").append(Build.BOARD).append("\n");
        s.append("HARDWARE ").append(Build.HARDWARE).append("\n");
        s.append("DISPLAY ").append(Build.DISPLAY).append("\n");
        s.append("FINGERPRINT ").append(Build.FINGERPRINT).append("\n");
        s.append("CPU_ABI ").append(Build.CPU_ABI).append(" / ").append(Build.CPU_ABI2).append("\n");
        DisplayMetrics m = getResources().getDisplayMetrics();
        s.append("SCREEN ").append(m.widthPixels).append("x").append(m.heightPixels)
                .append(" dpi ").append(m.densityDpi).append("\n");
        return s.toString();
    }

    private String codecs() {
        StringBuilder s = new StringBuilder("\n== MEDIACODEC (video only) ==\n");
        int n = MediaCodecList.getCodecCount();
        for (int i = 0; i < n; i++) {
            MediaCodecInfo ci = MediaCodecList.getCodecInfoAt(i);
            String[] types = ci.getSupportedTypes();
            boolean video = false;
            for (String t : types) if (t.startsWith("video/")) video = true;
            if (!video) continue;
            s.append(ci.isEncoder() ? "ENC " : "DEC ").append(ci.getName()).append(" : ");
            for (String t : types) s.append(t).append(" ");
            s.append("\n");
        }
        return s.toString();
    }

    private String packages() {
        StringBuilder s = new StringBuilder("\n== PACKAGES (key ones) ==\n");
        PackageManager pm = getPackageManager();
        List<PackageInfo> all = pm.getInstalledPackages(0);
        String[] keys = {"google", "youtube", "webview", "chrome", "wits", "ksw",
                "asuka", "autokit", "carlink", "opera", "gms", "gsf", "vending"};
        for (PackageInfo p : all) {
            String name = p.packageName.toLowerCase();
            for (String k : keys) {
                if (name.contains(k)) {
                    s.append(p.packageName).append("  v").append(p.versionName)
                            .append(" (").append(p.versionCode).append(")\n");
                    break;
                }
            }
        }
        s.append("total packages: ").append(all.size()).append("\n");
        return s.toString();
    }

    private String props() {
        StringBuilder s = new StringBuilder("\n== GETPROP (filtered) ==\n");
        try {
            Process p = Runtime.getRuntime().exec("getprop");
            BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()));
            String line;
            String[] keys = {"ro.product", "ro.build.version", "ro.board", "ro.hardware",
                    "ro.chipname", "ro.sf.lcd", "dalvik.vm.heapsize", "ro.kernel", "ro.build.fingerprint"};
            while ((line = r.readLine()) != null) {
                for (String k : keys) {
                    if (line.contains(k)) { s.append(line).append("\n"); break; }
                }
            }
        } catch (Throwable t) { s.append("getprop failed: ").append(t).append("\n"); }
        return s.toString();
    }

    private String file(String path, int maxLines) {
        StringBuilder s = new StringBuilder("\n== " + path + " ==\n");
        try {
            BufferedReader r = new BufferedReader(new FileReader(path));
            String line;
            int i = 0;
            while ((line = r.readLine()) != null && i++ < maxLines) s.append(line).append("\n");
            r.close();
        } catch (Throwable t) { s.append("unreadable\n"); }
        return s.toString();
    }

    private String mounts() {
        StringBuilder s = new StringBuilder("\n== MOUNTS (usb/storage/system) ==\n");
        try {
            BufferedReader r = new BufferedReader(new FileReader("/proc/mounts"));
            String line;
            while ((line = r.readLine()) != null) {
                if (line.contains("/storage") || line.contains("/mnt") || line.contains("/system"))
                    s.append(line).append("\n");
            }
            r.close();
        } catch (Throwable t) { s.append("unreadable\n"); }
        return s.toString();
    }

    private void saveReport() {
        List<File> roots = new ArrayList<File>();
        File[] dirs = {new File("/storage"), new File("/mnt")};
        for (File d : dirs) {
            File[] kids = d.listFiles();
            if (kids == null) continue;
            for (File k : kids) if (k.isDirectory()) roots.add(k);
        }
        StringBuilder res = new StringBuilder();
        int ok = 0;
        for (File d : roots) {
            if (!d.canWrite()) continue;
            File f = new File(d, "pta_report.txt");
            try {
                FileOutputStream o = new FileOutputStream(f);
                o.write(report.getBytes("UTF-8"));
                o.close();
                res.append("OK: ").append(f.getPath()).append("\n");
                ok++;
            } catch (Throwable t) { }
        }
        if (ok == 0) res.append("沒有找到可寫入的位置，請拍照畫面。\n");
        out.setText(res.toString() + "\n" + report);
    }
}
