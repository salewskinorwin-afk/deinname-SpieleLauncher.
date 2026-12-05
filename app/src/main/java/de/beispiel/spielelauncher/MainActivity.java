package de.beispiel.spielelauncher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.StateListDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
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

    private static final int ACCENT = Color.rgb(108, 77, 246);

    private SharedPreferences prefs;
    private final List<App> shown = new ArrayList<>();
    private int tab = 0;
    private int current = 0;
    private boolean inList = false;
    private ListView list;
    private ImageView previewIcon;
    private TextView previewName;

    private static class App {
        final String pkg, name;
        App(String pkg, String name) { this.pkg = pkg; this.name = name; }
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("launcher", MODE_PRIVATE);
        if (state != null) {
            tab = state.getInt("tab");
            inList = state.getBoolean("inList");
            current = state.getInt("current");
        }
    }

    // Startseite: Kategorie wählen
    private void showHome() {
        inList = false;
        list = null;
        LinearLayout root = screen();
        root.addView(text("SPIELE LAUNCHER", 18, ACCENT));

        LinearLayout row = new LinearLayout(this);
        View focus = null;
        for (int i = 0; i < 2; i++) {
            final int index = i;
            tab = i;
            int count = 0;
            Set<String> set = saved();
            for (App app : installedApps()) if (set.contains(app.pkg)) count++;
            Button card = button(TITLES[i] + "\n" + count + " Einträge", v -> {
                tab = index;
                current = 0;
                showList();
            });
            card.setTextSize(28);
            card.setTextColor(Color.WHITE);
            card.setBackground(cardBackground());
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, -1, 1);
            params.setMargins(dp(16), dp(24), dp(16), dp(24));
            row.addView(card, params);
            if (i == 0) focus = card;
        }
        root.addView(row, new LinearLayout.LayoutParams(-1, 0, 1));
        root.addView(button("APK installieren", v -> pickApk()));
        setContentView(root);
        focus.requestFocus();
    }

    // Liste links, Vorschau rechts
    private void showList() {
        inList = true;
        LinearLayout root = screen();
        root.addView(text(TITLES[tab].toUpperCase(), 24, ACCENT));

        LinearLayout middle = new LinearLayout(this);
        list = new ListView(this);
        list.setDivider(null);
        list.setAdapter(adapter);
        list.setOnItemClickListener((p, v, pos, id) -> {
            if (pos == current) launch(shown.get(pos));
            else select(pos);
        });
        list.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                if (pos != current) select(pos);
            }
            @Override public void onNothingSelected(AdapterView<?> p) { }
        });
        list.setOnItemLongClickListener((p, v, pos, id) -> { confirmRemove(shown.get(pos)); return true; });
        middle.addView(list, new LinearLayout.LayoutParams(0, -1, 1));

        LinearLayout preview = new LinearLayout(this);
        preview.setOrientation(LinearLayout.VERTICAL);
        preview.setGravity(Gravity.CENTER);
        previewIcon = new ImageView(this);
        preview.addView(previewIcon, new LinearLayout.LayoutParams(dp(144), dp(144)));
        previewName = text("", 22, Color.WHITE);
        preview.addView(previewName);
        middle.addView(preview, new LinearLayout.LayoutParams(0, -1, 1));
        root.addView(middle, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout bottom = new LinearLayout(this);
        bottom.addView(button("Zurück", v -> showHome()), new LinearLayout.LayoutParams(0, -2, 1));
        bottom.addView(button("Hinzufügen", v -> showAddDialog()), new LinearLayout.LayoutParams(0, -2, 1));
        bottom.addView(button("APK installieren", v -> pickApk()), new LinearLayout.LayoutParams(0, -2, 1));
        root.addView(bottom);
        setContentView(root);
        refresh();
        list.requestFocus();
        list.setSelection(current);
    }

    private LinearLayout screen() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(18, 18, 28));
        root.setPadding(dp(24), dp(12), dp(24), dp(12));
        return root;
    }

    private TextView text(String value, int size, int color) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setGravity(Gravity.CENTER);
        return view;
    }

    private StateListDrawable cardBackground() {
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_focused}, new ColorDrawable(ACCENT));
        states.addState(new int[]{android.R.attr.state_pressed}, new ColorDrawable(ACCENT));
        states.addState(new int[]{}, new ColorDrawable(Color.rgb(36, 36, 54)));
        return states;
    }

    private void select(int position) {
        current = position;
        updatePreview();
        adapter.notifyDataSetChanged();
    }

    private void updatePreview() {
        if (shown.isEmpty()) {
            previewIcon.setImageDrawable(null);
            previewName.setText("Noch nichts hier.\nTippe auf \"Hinzufügen\".");
            return;
        }
        App app = shown.get(current);
        previewIcon.setImageDrawable(iconOf(app));
        previewName.setText(app.name);
    }

    private Drawable iconOf(App app) {
        try {
            return getPackageManager().getApplicationIcon(app.pkg);
        } catch (PackageManager.NameNotFoundException e) {
            return getDrawable(R.drawable.icon);
        }
    }

    @Override
    public void onBackPressed() {
        if (inList) showHome();
        else super.onBackPressed();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("tab", tab);
        out.putBoolean("inList", inList);
        out.putInt("current", current);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (inList) showList();
        else showHome();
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
        current = Math.max(0, Math.min(current, shown.size() - 1));
        adapter.notifyDataSetChanged();
        updatePreview();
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
            boolean active = position == current;
            TextView row = text(shown.get(position).name, 22, active ? Color.WHITE : Color.LTGRAY);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(16), dp(10), dp(16), dp(10));
            row.setSingleLine(true);
            row.setBackgroundColor(active ? ACCENT : Color.TRANSPARENT);
            return row;
        }
    };
}
