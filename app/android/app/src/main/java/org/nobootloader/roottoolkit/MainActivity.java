package org.nobootloader.roottoolkit;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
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
    private final List<Tool> tools = new ArrayList<>();
    private LinearLayout toolList;
    private TextView toolCount;
    private CheckBox showPc;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        tools.addAll(ToolCatalog.load(this));
        Collections.sort(tools, new Comparator<Tool>() {
            @Override
            public int compare(Tool left, Tool right) {
                int leftRank = left.rank();
                int rightRank = right.rank();
                if (leftRank != rightRank) {
                    return leftRank < rightRank ? -1 : 1;
                }
                return left.name.compareToIgnoreCase(right.name);
            }
        });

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

        TextView catalogTitle = new TextView(this);
        catalogTitle.setText("On-device tool catalog");
        catalogTitle.setTextSize(20);
        layout.addView(catalogTitle);

        toolCount = new TextView(this);
        toolCount.setTextSize(14);
        toolCount.setPadding(0, pad / 2, 0, pad / 2);
        layout.addView(toolCount);

        TextView catalogHint = new TextView(this);
        catalogHint.setText("Descriptive catalog only: no exploit code, APK, binary or kernel "
                + "module is bundled. Open the upstream repository and confirm the build "
                + "with the Finder before running anything.");
        catalogHint.setTextSize(13);
        catalogHint.setPadding(0, 0, 0, pad / 2);
        layout.addView(catalogHint);

        showPc = new CheckBox(this);
        showPc.setText("Show PC-assisted tools too");
        showPc.setOnCheckedChangeListener((buttonView, isChecked) -> renderTools());
        layout.addView(showPc);

        toolList = new LinearLayout(this);
        toolList.setOrientation(LinearLayout.VERTICAL);
        layout.addView(toolList);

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

        renderTools();
        reportJson = buildReportJson();
        finderUrl = buildFinderUrl();
    }

    private void renderTools() {
        if (toolList == null) {
            return;
        }
        toolList.removeAllViews();
        int shown = 0;
        for (Tool tool : tools) {
            if (!showPc.isChecked() && !tool.isOnDevice()) {
                continue;
            }
            Button button = new Button(this);
            button.setAllCaps(false);
            button.setText(tool.buttonLabel());
            button.setOnClickListener(v -> showTool(tool));
            toolList.addView(button, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT));
            shown++;
        }
        if (shown == 0) {
            TextView empty = new TextView(this);
            empty.setText("No tools match the current filter.");
            toolList.addView(empty);
        }
        updateToolCount();
    }

    private void updateToolCount() {
        if (toolCount == null) {
            return;
        }
        int full = ToolCatalog.count(tools, "yes");
        int partial = ToolCatalog.count(tools, "partial");
        int pc = ToolCatalog.count(tools, "no");
        toolCount.setText(full + " fully on-device  ·  " + partial + " partial  ·  "
                + pc + " PC-assisted  ·  " + tools.size() + " documented");
    }

    private void showTool(Tool tool) {
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(pad, pad, pad, 0);

        TextView body = new TextView(this);
        body.setText(tool.describe());
        body.setTextSize(15);
        body.setTextIsSelectable(true);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(body);
        content.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        final AlertDialog[] holder = new AlertDialog[1];
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, pad / 2, 0, 0);
        addDialogButton(row, "Upstream", v -> openUrl(tool.repoUrl));
        addDialogButton(row, "Docs", v -> openUrl(tool.docsUrl));
        if (!tool.packageName.isEmpty() && isInstalled(tool.packageName)) {
            addDialogButton(row, "Open app", v -> openPackage(tool.packageName));
        }
        addDialogButton(row, "Close", v -> {
            if (holder[0] != null) {
                holder[0].dismiss();
            }
        });
        content.addView(row);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(tool.name)
                .setView(content)
                .create();
        holder[0] = dialog;
        dialog.show();
    }

    private void addDialogButton(LinearLayout row, String label, View.OnClickListener listener) {
        Button button = new Button(this);
        button.setAllCaps(false);
        button.setText(label);
        button.setOnClickListener(listener);
        row.addView(button, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
    }

    private void openUrl(String url) {
        if (url == null || url.trim().isEmpty()) {
            return;
        }
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (RuntimeException exc) {
            Toast.makeText(this, "No browser available", Toast.LENGTH_SHORT).show();
        }
    }

    private boolean isInstalled(String packageName) {
        return getPackageManager().getLaunchIntentForPackage(packageName) != null;
    }

    private void openPackage(String packageName) {
        Intent launch = getPackageManager().getLaunchIntentForPackage(packageName);
        if (launch == null) {
            Toast.makeText(this, "App is not installed", Toast.LENGTH_SHORT).show();
            return;
        }
        startActivity(launch);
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
        text.append("Security patch: ").append(securityPatch()).append('\n');
        String soc = socLabel();
        if (!soc.isEmpty()) {
            text.append("SoC: ").append(soc).append('\n');
        }
        text.append("Kernel: ").append(kernelVersion()).append('\n');
        text.append("ABI: ").append(primaryAbi()).append('\n');
        text.append("Build ID: ").append(Build.ID).append("\n\n");
        text.append("This companion reports public build information only. ")
                .append("It does not attempt to obtain root or access protected partitions.");
        return text.toString();
    }

    private static String kernelVersion() {
        String version = System.getProperty("os.version");
        return version == null || version.isEmpty() ? "unknown" : version;
    }

    /** Build.VERSION.SECURITY_PATCH exists only from API 23. */
    private static String securityPatch() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            return "unknown";
        }
        String patch = Build.VERSION.SECURITY_PATCH;
        return patch == null || patch.isEmpty() ? "unknown" : patch;
    }

    /** Build.SUPPORTED_ABIS exists only from API 21; use the legacy field before that. */
    @SuppressWarnings("deprecation")
    private static String primaryAbi() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            String[] abis = Build.SUPPORTED_ABIS;
            if (abis != null && abis.length > 0 && abis[0] != null && !abis[0].isEmpty()) {
                return abis[0];
            }
        }
        String abi = Build.CPU_ABI;
        return abi == null || abi.isEmpty() ? "unknown" : abi;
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
            device.put("abi", primaryAbi());
            android.put("release", Build.VERSION.RELEASE);
            android.put("sdk", Build.VERSION.SDK_INT);
            android.put("security_patch", securityPatch());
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
        addParam(builder, "spl", securityPatch());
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
