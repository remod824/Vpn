package my.vpn;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.Base64;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.util.*;

public class MainActivity extends Activity {
    private final List<String[]> servers = new ArrayList<>();
    private ArrayAdapter<String> adapter;
    private Button refresh;

    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setFitsSystemWindows(true);
        refresh = new Button(this);
        ListView list = new ListView(this);
        adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1);
        list.setAdapter(adapter);
        root.addView(refresh);
        root.addView(list);
        setContentView(root);
        refresh.setOnClickListener(v -> load());
        list.setOnItemClickListener((p, v, i, id) -> connect(servers.get(i)));
        load();
    }

    private void load() {
        refresh.setEnabled(false);
        refresh.setText("Загрузка…");
        new Thread(() -> {
            List<String[]> found = new ArrayList<>();
            try {
                HttpURLConnection c = (HttpURLConnection) new URL("https://www.vpngate.net/api/iphone/").openConnection();
                c.setConnectTimeout(15000);
                c.setReadTimeout(30000);
                try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"))) {
                    String line;
                    while ((line = r.readLine()) != null) {
                        if (line.startsWith("*") || line.startsWith("#")) continue;
                        String[] f = line.split(",", -1);
                        if (f.length >= 15) found.add(f);
                    }
                } finally {
                    c.disconnect();
                }
            } catch (Exception ignored) { }
            runOnUiThread(() -> show(found));
        }).start();
    }

    private void show(List<String[]> found) {
        refresh.setEnabled(true);
        refresh.setText(found.isEmpty() ? "Не загрузилось. Повторить" : "Обновить список");
        servers.clear();
        servers.addAll(found);
        adapter.clear();
        for (String[] f : found) {
            String speed = f[4];
            try { speed = (Long.parseLong(f[4]) / 1000000) + " Мбит/с"; } catch (Exception ignored) { }
            adapter.add(f[5] + "  •  " + speed + "  •  пинг " + f[3]);
        }
    }

    private void connect(String[] f) {
        try {
            byte[] config = Base64.decode(f[f.length - 1], Base64.DEFAULT);
            try (FileOutputStream out = new FileOutputStream(new File(getCacheDir(), "server.ovpn"))) {
                out.write(config);
                out.write("\ndata-ciphers AES-256-GCM:AES-128-GCM:AES-128-CBC\n".getBytes("UTF-8"));
            }
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(Uri.parse("content://my.vpn.files/server.ovpn"), "application/x-openvpn-profile");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(i);
        } catch (Exception e) {
            Toast.makeText(this, "Установите OpenVPN for Android", Toast.LENGTH_LONG).show();
        }
    }
}
