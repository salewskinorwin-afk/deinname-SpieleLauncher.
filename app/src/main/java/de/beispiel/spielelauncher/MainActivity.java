package de.beispiel.spielelauncher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Configuration;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class MainActivity extends Activity {
    private static final int PICK_APK = 1;
    private static final String[] KEYS = {"spiele", "emulatoren"};
    private static final String[] TITLES = {"Spiele", "Emulatoren"};

    private SharedPreferences prefs;
    private final List<App> shown = new ArrayList<>();
    private final Button[] tabs = new Button[2];
    private int tab = 0;
    private GridView grid;
    private TextView empty;

    private static class App {
        final String pkg, name;
        App(String pkg, String name) { this.pkg = pkg; this.name = name; }
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("launcher", MODE_PRIVATE);
        if (state != null) tab = state.getInt("tab");

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(18, 18, 28));
        root.setPadding(dp(12), dp(12), dp(12), dp(12));

        LinearLayout tabRow = new LinearLayout(this);
        for (int i = 0; i < 2; i++) {
            final int index = i;
            tabs[i] = button(TITLES[i], v -> { tab = index; refresh(); });
            tabRow.addView(tabs[i], new LinearLayout.LayoutParams(0, dp(52), 1));
        }
        root.addView(tabRow);

        empty = new TextView(this);
        empty.setText("Noch nichts hier.\nTippe unten auf \"Hinzufügen\".");
        empty.setTextColor(Color.LTGRAY);
        empty.setGravity(Gravity.CENTER);
        root.addView(empty, new LinearLayout.LayoutParams(-1, 0, 1));

        grid = new GridView(this);
        grid.setNumColumns(GridView.AUTO_FIT);
        grid.setColumnWidth(dp(100));
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        grid.setVerticalSpacing(dp(16));
        grid.setPadding(0, dp(16), 0, dp(16));
        grid.setAdapter(adapter);
        grid.setOnItemClickListener((p, v, pos, id) -> launch(shown.get(pos)));
        grid.setOnItemLongClickListener((p, v, pos, id) -> { confirmRemove(shown.get(pos)); return true; });
        root.addView(grid, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout bottom = new LinearLayout(this);
        bottom.addView(button("Hinzufügen", v -> showAddDialog()),
                new LinearLayout.LayoutParams(0, dp(56), 1));
        bottom.addView(button("APK installieren", v -> pickApk()),
                new LinearLayout.LayoutParams(0, dp(56), 1));
        root.addView(bottom);

        setContentView(root);
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("tab", tab);
    }

    @Override
    public void onConfigurationChanged(Configuration config) {
        super.onConfigurationChanged(config);
        adapter.notifyDataSetChanged();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private Button button(String text, View.OnClickListener listener) {
        Button b = new Button(this);
        b.setText(text);
        b.setOnClickListener(listener);
        return b;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private Set<String> saved() {
        // Kopie, weil das Set aus SharedPreferences nicht verändert werden darf
        return new HashSet<>(prefs.getStringSet(KEYS[tab], new HashSet<>()));
    }

    private void save(Set<String> set) {
        prefs.edit().putStringSet(KEYS[tab], set).apply();
        refresh();
    }

    private List<App> installedApps() {
        PackageManager pm = getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<App> result = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (ResolveInfo info : pm.queryIntentActivities(main, 0)) {
            String pkg = info.activityInfo.packageName;
            if (!pkg.equals(getPackageName()) && seen.add(pkg)) {
                result.add(new App(pkg, info.loadLabel(pm).toString()));
            }
        }
        result.sort((a, b) -> a.name.compareToIgnoreCase(b.name));
        return result;
    }

    private void refresh() {
        Set<String> set = saved();
        shown.clear();
        for (App app : installedApps()) {
            if (set.contains(app.pkg)) shown.add(app);
        }
        for (int i = 0; i < 2; i++) tabs[i].setAlpha(i == tab ? 1f : 0.45f);
        empty.setVisibility(shown.isEmpty() ? View.VISIBLE : View.GONE);
        grid.setVisibility(shown.isEmpty() ? View.GONE : View.VISIBLE);
        adapter.notifyDataSetChanged();
    }

    private void showAddDialog() {
        Set<String> set = saved();
        List<App> available = installedApps();
        available.removeIf(app -> set.contains(app.pkg));
        if (available.isEmpty()) {
            toast("Keine weiteren Apps gefunden");
            return;
        }
        String[] names = new String[available.size()];
        for (int i = 0; i < names.length; i++) names[i] = available.get(i).name;
        boolean[] checked = new boolean[names.length];

        new AlertDialog.Builder(this)
                .setTitle("Zu " + TITLES[tab] + " hinzufügen")
                .setMultiChoiceItems(names, checked, (d, which, on) -> checked[which] = on)
                .setPositiveButton("Hinzufügen", (d, w) -> {
                    for (int i = 0; i < checked.length; i++) {
                        if (checked[i]) set.add(available.get(i).pkg);
                    }
                    save(set);
                })
                .setNegativeButton("Abbrechen", null)
                .show();
    }

    private void confirmRemove(App app) {
        new AlertDialog.Builder(this)
                .setTitle(app.name)
                .setMessage("Aus dem Launcher entfernen? Die App bleibt installiert.")
                .setPositiveButton("Entfernen", (d, w) -> {
                    Set<String> set = saved();
                    set.remove(app.pkg);
                    save(set);
                })
                .setNegativeButton("Abbrechen", null)
                .show();
    }

    private void launch(App app) {
        Intent intent = getPackageManager().getLaunchIntentForPackage(app.pkg);
        if (intent == null) toast("App kann nicht gestartet werden");
        else startActivity(intent);
    }

    private void pickApk() {
        if (!getPackageManager().canRequestPackageInstalls()) {
            toast("Bitte Installation erlauben, dann erneut tippen");
            startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + getPackageName())));
            return;
        }
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType("*/*");
        startActivityForResult(intent, PICK_APK);
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != PICK_APK || result != RESULT_OK || data == null) return;
        Intent install = new Intent(Intent.ACTION_VIEW)
                .setDataAndType(data.getData(), "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivity(install);
        } catch (Exception e) {
            toast("Installation konnte nicht gestartet werden");
        }
    }

    private void toast(String text) {
        Toast.makeText(this, text, Toast.LENGTH_LONG).show();
    }

    private final BaseAdapter adapter = new BaseAdapter() {
        @Override public int getCount() { return shown.size(); }
        @Override public Object getItem(int position) { return shown.get(position); }
        @Override public long getItemId(int position) { return position; }

        @Override
        public View getView(int position, View old, ViewGroup parent) {
            App app = shown.get(position);
            LinearLayout cell = new LinearLayout(MainActivity.this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);

            ImageView icon = new ImageView(MainActivity.this);
            try {
                icon.setImageDrawable(getPackageManager().getApplicationIcon(app.pkg));
            } catch (PackageManager.NameNotFoundException e) {
                icon.setImageResource(R.drawable.icon);
            }
            cell.addView(icon, new LinearLayout.LayoutParams(dp(72), dp(72)));

            TextView name = new TextView(MainActivity.this);
            name.setText(app.name);
            name.setTextColor(Color.WHITE);
            name.setGravity(Gravity.CENTER);
            name.setLines(2);
            cell.addView(name);
            return cell;
        }
    };
}
