package org.nobootloader.roottoolkit;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Loads the bundled, descriptive tool catalog from assets/tools.json. */
public final class ToolCatalog {

    public static final String ASSET = "tools.json";

    private ToolCatalog() {
    }

    public static List<Tool> load(Context context) {
        try (InputStream input = context.getAssets().open(ASSET)) {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            int read;
            while ((read = input.read(chunk)) != -1) {
                buffer.write(chunk, 0, read);
            }
            // Literal "UTF-8" keeps this valid on API 17/18.
            JSONObject root = new JSONObject(
                    new String(buffer.toByteArray(), "UTF-8"));
            JSONArray array = root.optJSONArray("tools");
            if (array == null) {
                return Collections.emptyList();
            }
            List<Tool> tools = new ArrayList<>();
            for (int i = 0; i < array.length(); i++) {
                JSONObject item = array.optJSONObject(i);
                if (item != null) {
                    tools.add(Tool.fromJson(item));
                }
            }
            return tools;
        } catch (Exception ignored) {
            return Collections.emptyList();
        }
    }

    public static int count(List<Tool> tools, String state) {
        int total = 0;
        for (Tool tool : tools) {
            if (state.equals(tool.onDevice)) {
                total++;
            }
        }
        return total;
    }
}
