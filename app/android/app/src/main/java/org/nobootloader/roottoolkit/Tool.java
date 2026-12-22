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
    public final String channel;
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
        channel = json.optString("channel", "none");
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

    public String categoryLabel() {
        switch (category) {
            case "kernel":
                return "קרנל";
            case "chipset":
                return "צ'יפסט";
            default:
                return category;
        }
    }

    public String modeLabel() {
        switch (mode) {
            case "apk":
                return "אפליקציית APK על המכשיר";
            case "shizuku":
                return "APK + Shizuku";
            case "mixed":
                return "משולב: פורט/אפליקציה במכשיר, השרשרת הרשמית דרך ADB";
            case "terminal":
                return "בינארי טרמינל במכשיר";
            default:
                return "בנייה/דחיפה מהמחשב";
        }
    }

    public String channelLabel() {
        switch (channel) {
            case "app":
                return "אפליקציה בלבד (ללא ADB)";
            case "adb":
                return "דורש shell — ADB או Shizuku";
            case "bootloader":
                return "דורש bootloader";
            default:
                return "לא ערוץ root";
        }
    }

    public String deviceLabel() {
        switch (onDevice) {
            case "yes":
                return "רץ במכשיר";
            case "partial":
                return "חלקית במכשיר";
            default:
                return "דורש מחשב";
        }
    }

    public String persistenceLabel() {
        switch (persistence) {
            case "temp":
                return "זמני — reboot מנקה";
            case "persistent":
                return "קבוע עד הסרה ידנית";
            default:
                return "לא ידוע / תלוי במימוש";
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
            text.append("הרצה: ").append(run).append("\n\n");
        }
        if (!category.isEmpty()) {
            text.append("קטגוריה: ").append(categoryLabel()).append('\n');
        }
        if (!cve.isEmpty()) {
            text.append("CVE: ").append(cve).append('\n');
        }
        text.append("מצב: ").append(modeLabel()).append('\n');
        text.append("ערוץ: ").append(channelLabel()).append('\n');
        text.append("מנהל SU: ").append(manager).append('\n');
        text.append("שרידות: ").append(persistenceLabel()).append("\n\n");
        if (!requires.isEmpty()) {
            text.append("דרישות:\n");
            for (String requirement : requires) {
                text.append("• ").append(requirement).append('\n');
            }
        }
        text.append("\nרשומת קטלוג בלבד: הקטלוג אינו כולל קוד כלים. האפליקציה יכולה "
                + "להוריד ולהריץ רכיבים מוצמדים רק לאחר אימות ב-SHA-256 (mtk-su, או "
                + "unisoc-su.sh ו-cli-pie דרך ה-shell של EngineerMode), ורק בלחיצת "
                + "כפתור. התאמת build אינה הוכחה לתאימות — אשרו ב-Finder ובמאגר המקור "
                + "לפני הרצה.");
        return text.toString();
    }
}
