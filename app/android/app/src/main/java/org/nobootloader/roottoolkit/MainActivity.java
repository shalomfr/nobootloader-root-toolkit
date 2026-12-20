package org.nobootloader.roottoolkit;

import android.app.Activity;
import android.os.Build;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public final class MainActivity extends Activity {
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
        info.setText(
            "Device diagnostics (read-only)\n\n"
            + "Manufacturer: " + Build.MANUFACTURER + "\n"
            + "Model: " + Build.MODEL + "\n"
            + "Device: " + Build.DEVICE + "\n"
            + "Product: " + Build.PRODUCT + "\n"
            + "Android: " + Build.VERSION.RELEASE + "\n"
            + "SDK: " + Build.VERSION.SDK_INT + "\n"
            + "ABI: " + Build.SUPPORTED_ABIS[0] + "\n\n"
            + "This companion currently reports public build information only. "
            + "It does not attempt to obtain root or access protected partitions."
        );
        info.setTextSize(16);
        info.setPadding(0, pad, 0, 0);
        layout.addView(info);

        scroll.addView(layout);
        setContentView(scroll);
    }
}
