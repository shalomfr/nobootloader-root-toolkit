package org.nobootloader.roottoolkit;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * One documented tool from the repository catalog.
 *
 * The catalog is descriptive only: it never contains exploit code, binaries or
 * kernel modules. Each entry points at its upstream repository and docs.
 */
public final class Tool {

    public final String id;
    public final String name;
    public final String cve;
    public final String category;
    public final String mode;
    public final String onDevice;
    public final String run;
    public final String summary;
    public final List<String> requires;
    public final String manager;
    public final String persistence;
    public final String docsUrl;
    public final String repoUrl;
    public final String packageName;

    private Tool(JSONObject json) {
        id = json.optString("id", "");
        name = json.optString("name", id);
        cve = json.optString("cve", "");
        category = json.optString("category", "");
        mode = json.optString("mode", "pc");
        onDevice = json.optString("on_device", "no");
        run = json.optString("run", "");
        summary = json.optString("summary", "");
        manager = json.optString("manager", "");
        persistence = json.optString("persistence", "unknown");
        docsUrl = json.optString("docs", "");
        repoUrl = json.optString("repo", "");
        packageName = json.optString("package", "");
        requires = readArray(json.optJSONArray("requires"));
    }

    private static List<String> readArray(JSONArray array) {
        if (array == null) {
            return Collections.emptyList();
        }
        List<String> values = new ArrayList<>();
        for (int i = 0; i < array.length(); i++) {
            String value = array.optString(i, "").trim();
            if (!value.isEmpty()) {
                values.add(value);
            }
        }
        return Collections.unmodifiableList(values);
    }

    public static Tool fromJson(JSONObject json) {
        return new Tool(json);
    }

    /** True when at least part of the workflow has a documented on-device path. */
    public boolean isOnDevice() {
        return !"no".equals(onDevice);
    }

    public boolean isFullyOnDevice() {
        return "yes".equals(onDevice);
    }

    public int rank() {
        if ("yes".equals(onDevice)) {
            return 0;
        }
        if ("partial".equals(onDevice)) {
            return 1;
        }
        return 2;
    }

    public String modeLabel() {
        switch (mode) {
            case "apk":
                return "APK on the device";
            case "shizuku":
                return "APK + Shizuku";
            case "mixed":
                return "Mixed: on-device port/app, official chain via ADB";
            case "terminal":
                return "Terminal binary on the device";
            default:
                return "PC-assisted build/push";
        }
    }

    public String deviceLabel() {
        switch (onDevice) {
            case "yes":
                return "runs on-device";
            case "partial":
                return "partially on-device";
            default:
                return "requires a PC";
        }
    }

    public String persistenceLabel() {
        switch (persistence) {
            case "temp":
                return "temporary — reboot clears it";
            case "persistent":
                return "persistent until removed manually";
            default:
                return "unknown / depends on implementation";
        }
    }

    public String buttonLabel() {
        return name + "  ·  " + deviceLabel();
    }

    public String describe() {
        StringBuilder text = new StringBuilder();
        if (!summary.isEmpty()) {
            text.append(summary).append("\n\n");
        }
        if (!run.isEmpty()) {
            text.append("Run: ").append(run).append("\n\n");
        }
        if (!cve.isEmpty()) {
            text.append("CVE: ").append(cve).append('\n');
        }
        text.append("Mode: ").append(modeLabel()).append('\n');
        text.append("Manager: ").append(manager).append('\n');
        text.append("Persistence: ").append(persistenceLabel()).append("\n\n");
        if (!requires.isEmpty()) {
            text.append("Requirements:\n");
            for (String requirement : requires) {
                text.append("• ").append(requirement).append('\n');
            }
        }
        text.append("\nCatalog entry only: the catalog ships no tool code. The app can fetch ")
                .append("and run pinned components only after verifying them by SHA-256 ")
                .append("(mtk-su, or unisoc-su.sh and cli-pie through EngineerMode's shell), ")
                .append("and only when you press a button. A matching build is not proof of ")
                .append("compatibility — confirm with the Finder and the upstream project ")
                .append("before running anything.");
        return text.toString();
    }
}
