package org.nobootloader.roottoolkit;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Locale;

/**
 * Read-only device companion.
 *
 * Shows public build information, exports it as JSON, and hands it to the
 * repository's Finder. It never requests root and never touches protected
 * partitions; anything that needs ADB or elevated privileges is reported as
 * unavailable instead of being attempted.
 */
public final class MainActivity extends Activity {

    private static final String FINDER_BASE =
            "https://unisocsu.github.io/nobootloader-root-toolkit/finder.html";

    private String reportJson = "{}";
    private String finderUrl = FINDER_BASE;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ScrollView scroll = new ScrollView(this);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        layout.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(this);
        title.setText("Root Toolkit Companion");
        title.setTextSize(24);
        layout.addView(title);

        TextView info = new TextView(this);
        info.setText(buildSummary());
        info.setTextSize(16);
        info.setPadding(0, pad, 0, pad);
        layout.addView(info);

        Button share = new Button(this);
        share.setText("Share JSON report");
        share.setOnClickListener(v -> shareReport());
        layout.addView(share);

        Button finder = new Button(this);
        finder.setText("Open in Finder");
        finder.setOnClickListener(v -> openFinder());
        layout.addView(finder);

        Button copy = new Button(this);
        copy.setText("Copy Finder link");
        copy.setOnClickListener(v -> copyFinderLink());
        layout.addView(copy);

        scroll.addView(layout);
        setContentView(scroll);

        reportJson = buildReportJson();
        finderUrl = buildFinderUrl();
    }

    private String buildSummary() {
        StringBuilder text = new StringBuilder();
        text.append("Device diagnostics (read-only)\n\n");
        text.append("Manufacturer: ").append(Build.MANUFACTURER).append('\n');
        text.append("Model: ").append(Build.MODEL).append('\n');
        text.append("Device: ").append(Build.DEVICE).append('\n');
        text.append("Product: ").append(Build.PRODUCT).append('\n');
        text.append("Android: ").append(Build.VERSION.RELEASE).append('\n');
        text.append("SDK: ").append(Build.VERSION.SDK_INT).append('\n');
        text.append("Security patch: ").append(Build.VERSION.SECURITY_PATCH).append('\n');
        String soc = socLabel();
        if (!soc.isEmpty()) {
            text.append("SoC: ").append(soc).append('\n');
        }
        text.append("Kernel: ").append(kernelVersion()).append('\n');
        text.append("ABI: ").append(Build.SUPPORTED_ABIS[0]).append('\n');
        text.append("Build ID: ").append(Build.ID).append("\n\n");
        text.append("This companion reports public build information only. ")
                .append("It does not attempt to obtain root or access protected partitions.");
        return text.toString();
    }

    private static String kernelVersion() {
        String version = System.getProperty("os.version");
        return version == null || version.isEmpty() ? "unknown" : version;
    }

    private static String socLabel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            return "";
        }
        String manufacturer = Build.SOC_MANUFACTURER == null ? "" : Build.SOC_MANUFACTURER;
        String model = Build.SOC_MODEL == null ? "" : Build.SOC_MODEL;
        return (manufacturer + " " + model).trim();
    }

    private static String chipsetKey() {
        String soc = Build.VERSION.SDK_INT < Build.VERSION_CODES.S
                ? "" : String.valueOf(Build.SOC_MANUFACTURER).toLowerCase(Locale.ROOT);
        if (soc.contains("qualcomm")) return "snapdragon";
        if (soc.contains("mediatek")) return "mediatek";
        if (soc.contains("google")) return "tensor";
        if (soc.contains("samsung")) return "exynos";
        if (soc.contains("unisoc") || soc.contains("spreadtrum")) return "unisoc";
        if (soc.contains("amlogic")) return "amlogic";
        if (soc.contains("hisilicon")) return "kirin";
        return "";
    }

    private static String manufacturerKey() {
        String manufacturer = Build.MANUFACTURER == null
                ? "" : Build.MANUFACTURER.toLowerCase(Locale.ROOT);
        if (manufacturer.contains("samsung")) return "samsung";
        if (manufacturer.contains("google")) return "google";
        if (manufacturer.contains("xiaomi") || manufacturer.contains("redmi")
                || manufacturer.contains("poco")) return "xiaomi";
        if (manufacturer.contains("oneplus")) return "oneplus";
        if (manufacturer.contains("oppo")) return "oppo";
        if (manufacturer.contains("realme")) return "realme";
        if (manufacturer.contains("vivo") || manufacturer.contains("iqoo")) return "vivo";
        if (manufacturer.contains("honor")) return "honor";
        if (manufacturer.contains("nothing")) return "nothing";
        if (manufacturer.contains("lenovo")) return "lenovo";
        if (manufacturer.contains("motorola")) return "motorola";
        if (manufacturer.contains("sony")) return "sony";
        if (manufacturer.contains("amazon")) return "amazon";
        if (manufacturer.contains("tcl")) return "tcl";
        if (manufacturer.contains("meta")) return "meta";
        return "";
    }

    private String buildReportJson() {
        JSONObject device = new JSONObject();
        JSONObject android = new JSONObject();
        JSONObject kernel = new JSONObject();
        JSONObject report = new JSONObject();
        try {
            device.put("manufacturer_raw", Build.MANUFACTURER);
            device.put("manufacturer", manufacturerKey());
            device.put("brand", Build.BRAND);
            device.put("model", Build.MODEL);
            device.put("device", Build.DEVICE);
            device.put("product", Build.PRODUCT);
            device.put("chipset", chipsetKey());
            device.put("abi", Build.SUPPORTED_ABIS[0]);
            android.put("release", Build.VERSION.RELEASE);
            android.put("sdk", Build.VERSION.SDK_INT);
            android.put("security_patch", Build.VERSION.SECURITY_PATCH);
            android.put("build_id", Build.ID);
            android.put("fingerprint", Build.FINGERPRINT);
            kernel.put("raw", kernelVersion());
            report.put("schema", 1);
            report.put("read_only", true);
            report.put("source", "android-companion");
            report.put("device", device);
            report.put("android", android);
            report.put("kernel", kernel);
        } catch (JSONException ignored) {
            return "{}";
        }
        return report.toString();
    }

    private String buildFinderUrl() {
        Uri.Builder builder = Uri.parse(FINDER_BASE).buildUpon();
        addParam(builder, "mfr", manufacturerKey());
        String model = Build.MODEL == null ? "" : Build.MODEL.trim();
        String device = Build.DEVICE == null ? "" : Build.DEVICE.trim();
        if (!device.isEmpty() && !model.toLowerCase(Locale.ROOT).contains(device.toLowerCase(Locale.ROOT))) {
            model = (model + " " + device).trim();
        }
        addParam(builder, "model", model);
        String release = Build.VERSION.RELEASE == null ? "" : Build.VERSION.RELEASE;
        int dot = release.indexOf('.');
        addParam(builder, "android", dot > 0 ? release.substring(0, dot) : release);
        addParam(builder, "kernel", kernelVersion());
        addParam(builder, "chipset", chipsetKey());
        addParam(builder, "spl", Build.VERSION.SECURITY_PATCH);
        return builder.build().toString();
    }

    private static void addParam(Uri.Builder builder, String key, String value) {
        if (value != null && !value.trim().isEmpty() && !"unknown".equals(value)) {
            builder.appendQueryParameter(key, value);
        }
    }

    private void shareReport() {
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_SUBJECT, "Root Toolkit diagnostic report");
        intent.putExtra(Intent.EXTRA_TEXT, reportJson);
        startActivity(Intent.createChooser(intent, "Share report"));
    }

    private void openFinder() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(finderUrl)));
        } catch (RuntimeException exc) {
            Toast.makeText(this, "No browser available", Toast.LENGTH_SHORT).show();
        }
    }

    private void copyFinderLink() {
        ClipboardManager clipboard =
                (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard == null) {
            return;
        }
        clipboard.setPrimaryClip(ClipData.newPlainText("Finder link", finderUrl));
        Toast.makeText(this, "Finder link copied", Toast.LENGTH_SHORT).show();
    }
}
