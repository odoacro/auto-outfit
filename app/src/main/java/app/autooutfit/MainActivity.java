package app.autooutfit;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import app.autooutfit.Model.Cat;
import app.autooutfit.Model.Climate;
import app.autooutfit.Model.Garment;
import app.autooutfit.Model.PlanDay;
import app.autooutfit.Model.Use;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TimeZone;

public class MainActivity extends Activity {
    // Paleta de la interfaz: fondo casi negro, tarjetas grafito y un acento verde salvia.
    private static final int BG = 0xFF111214, CARD = 0xFF1B1C20, LINE = 0xFF2C2D33;
    private static final int TEXT = 0xFFECECEE, MUTED = 0xFF8E9096, ACCENT = 0xFFA9C1A6, WARN = 0xFFE0B36A;

    private static final String[] WEEKDAYS = {"lunes", "martes", "miércoles", "jueves", "viernes", "sábado", "domingo"};
    private static final String[] MONTHS = {"ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic"};
    private static final String[] LEVELS = {"Deportivo", "Diario", "Arreglado", "De vestir"};

    /** Colores que se pueden asignar a una prenda. */
    private static final int[] PALETTE = {
            0x1C1C1E, 0x45474C, 0x80838A, 0xC8CACE, 0xF2F2F0, 0x1E2B45,
            0x2E4A7A, 0x3F5F8A, 0x6F8DB3, 0xA9C4E4, 0xC6DDF0, 0x5B6340,
            0x8FA58C, 0x2F4A3A, 0x6B2A33, 0x5C4033, 0xB9A589, 0xA8865A,
    };

    private static final String RELEASE = "https://github.com/odoacro/auto-outfit/releases/download/latest/";
    private static final String INSTALL = "app.autooutfit.INSTALL";

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Random rnd = new Random();
    private Store store;
    private LinearLayout content;
    private ScrollView scroll;
    private final TextView[] tabs = new TextView[3];
    private int tab;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        store = Store.load(this, today());
        buildShell();
        refreshDay();
        if (INSTALL.equals(getIntent().getAction())) onInstallResult(getIntent());
        checkUpdate(false);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshDay();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (INSTALL.equals(intent.getAction())) onInstallResult(intent);
    }

    /** Al abrir o volver a la app: apunta los días pasados y rellena los que falten. */
    private void refreshDay() {
        store.catchUp(today());
        boolean[] locked = new boolean[store.plan.size()];
        boolean any = false;
        for (int i = 0; i < locked.length; i++) {
            PlanDay d = store.plan.get(i);
            locked[i] = !d.items.isEmpty() || !d.warning.isEmpty();
            any |= !locked[i];
        }
        if (any) plan(locked, new HashSet<>());
        store.save();
        render();
    }

    private void plan(boolean[] locked, Set<String> avoid) {
        Planner.plan(store.wardrobe, store.plan, locked, store.history, store.settings, avoid, rnd);
    }

    private void replanDay(int index, boolean different) {
        boolean[] locked = new boolean[store.plan.size()];
        java.util.Arrays.fill(locked, true);
        locked[index] = false;
        Set<String> avoid = new HashSet<>();
        if (different) avoid.add(Planner.signature(store.plan.get(index).items, Planner.index(store.wardrobe)));
        plan(locked, avoid);
        store.save();
        render();
    }

    private void replanAll(boolean different) {
        Set<String> avoid = new HashSet<>();
        if (different) {
            Map<String, Garment> byId = Planner.index(store.wardrobe);
            for (PlanDay d : store.plan) avoid.add(Planner.signature(d.items, byId));
        }
        plan(new boolean[store.plan.size()], avoid);
        store.save();
        render();
    }

    private static int today() {
        long now = System.currentTimeMillis();
        return (int) Math.floorDiv(now + TimeZone.getDefault().getOffset(now), 86_400_000L);
    }

    // ---------- Estructura ----------

    private void buildShell() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);

        scroll = new ScrollView(this);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20), dp(28), dp(20), dp(24));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        View line = new View(this);
        line.setBackgroundColor(LINE);
        root.addView(line, new LinearLayout.LayoutParams(-1, dp(1)));

        LinearLayout nav = new LinearLayout(this);
        nav.setBackgroundColor(BG);
        String[] names = {"Semana", "Armario", "Ajustes"};
        for (int i = 0; i < 3; i++) {
            final int t = i;
            TextView tv = text(names[i], 14, MUTED);
            tv.setGravity(Gravity.CENTER);
            tv.setPadding(0, dp(16), 0, dp(18));
            tv.setOnClickListener(v -> {
                tab = t;
                render();
                scroll.scrollTo(0, 0);
            });
            tabs[i] = tv;
            nav.addView(tv, new LinearLayout.LayoutParams(0, -2, 1));
        }
        root.addView(nav);
        setContentView(root);
    }

    private void render() {
        for (int i = 0; i < 3; i++) {
            tabs[i].setTextColor(i == tab ? ACCENT : MUTED);
            tabs[i].setTypeface(Typeface.create("sans-serif-medium", i == tab ? Typeface.BOLD : Typeface.NORMAL));
        }
        content.removeAllViews();
        if (tab == 0) renderWeek();
        else if (tab == 1) renderWardrobe();
        else renderSettings();
    }

    // ---------- Semana ----------

    private void renderWeek() {
        title("Tu semana");
        String laundry = "a mano";
        if (store.settings.laundryDay >= 0) {
            String w = WEEKDAYS[store.settings.laundryDay];
            laundry = "los " + (w.endsWith("s") ? w : w + "s");
        }
        subtitle("Colada " + laundry + ". Marca el tiempo de cada día y la app ajusta la ropa.");
        LinearLayout actions = row();
        actions.addView(pill("Nueva semana", true, v -> replanAll(true)));
        content.addView(actions, margins(-1, -2, 0, dp(4), 0, dp(8)));

        int today = today();
        for (int i = 0; i < store.plan.size(); i++) content.addView(dayCard(store.plan.get(i), i, today));
    }

    private View dayCard(PlanDay d, int index, int today) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(14), dp(16), dp(10));
        boolean isToday = d.day == today;
        card.setBackground(rounded(CARD, 18, isToday ? ACCENT : 0));

        LinearLayout head = row();
        TextView name = text(dateLabel(d.day, today), 17, TEXT);
        name.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        head.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
        if (d.work) head.addView(text("Trabajo", 12, ACCENT));
        card.addView(head);

        LinearLayout chips = row();
        for (Climate c : Climate.values()) {
            TextView chip = chip(c.label, d.climate == c);
            chip.setOnClickListener(v -> {
                if (d.climate == c) return;
                d.climate = c;
                replanDay(index, false);
            });
            chips.addView(chip, margins(-2, -2, 0, 0, dp(6), 0));
        }
        View gap = new View(this);
        chips.addView(gap, new LinearLayout.LayoutParams(0, 1, 1));
        TextView work = chip("Trabajo", d.work);
        work.setOnClickListener(v -> {
            d.work = !d.work;
            replanDay(index, false);
        });
        chips.addView(work);
        card.addView(chips, margins(-1, -2, 0, dp(12), 0, dp(8)));

        for (String id : d.items) {
            Garment g = store.garment(id);
            if (g == null) continue;
            card.addView(itemRow(g));
        }
        if (!d.note.isEmpty()) {
            TextView note = text(d.note, 13, MUTED);
            card.addView(note, margins(-1, -2, 0, dp(6), 0, 0));
        }
        if (!d.warning.isEmpty()) {
            TextView warn = text(d.warning, 13, WARN);
            card.addView(warn, margins(-1, -2, 0, dp(6), 0, 0));
        }

        if (!d.work) {
            TextView other = text("Otra combinación", 13, ACCENT);
            other.setPadding(dp(8), dp(10), 0, dp(4));
            other.setGravity(Gravity.END);
            other.setOnClickListener(v -> replanDay(index, true));
            card.addView(other, new LinearLayout.LayoutParams(-1, -2));
        } else {
            card.addView(text("La ropa de trabajo sigue tu guía formal.", 12, MUTED), margins(-1, -2, 0, dp(8), 0, dp(4)));
        }
        return withMargin(card, 0, dp(12), 0, 0);
    }

    private View itemRow(Garment g) {
        LinearLayout r = row();
        r.setPadding(0, dp(5), 0, dp(5));
        r.addView(swatch(g.color, 14), margins(dp(14), dp(14), 0, 0, dp(12), 0));
        r.addView(text(g.name, 15, TEXT));
        return r;
    }

    private String dateLabel(int day, int today) {
        Calendar c = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.ROOT);
        c.setTimeInMillis(day * 86_400_000L);
        String base = WEEKDAYS[PlanDay.weekday(day)] + " " + c.get(Calendar.DAY_OF_MONTH) + " " + MONTHS[c.get(Calendar.MONTH)];
        if (day == today) return "Hoy · " + base;
        if (day == today + 1) return "Mañana · " + base;
        return base.substring(0, 1).toUpperCase(Locale.ROOT) + base.substring(1);
    }

    // ---------- Armario ----------

    private void renderWardrobe() {
        title("Armario");
        int dirty = 0, active = 0;
        for (Garment g : store.wardrobe) {
            if (g.active) active++;
            if (g.washEvery > 0 && g.usedSinceWash > 0) dirty++;
        }
        subtitle(active + " prendas en las combinaciones · " + dirty + " con usos desde la colada");
        LinearLayout actions = row();
        actions.addView(pill("He puesto la colada", true, v -> new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle("¿Colada hecha?")
                .setMessage("Toda la ropa vuelve a contar como limpia.")
                .setPositiveButton("Sí", (dlg, w) -> {
                    Planner.laundry(store.wardrobe);
                    store.save();
                    render();
                })
                .setNegativeButton("No", null)
                .show()), margins(-2, -2, 0, 0, dp(8), 0));
        actions.addView(pill("Añadir prenda", false, v -> editGarment(null)));
        content.addView(actions, margins(-1, -2, 0, dp(4), 0, dp(8)));

        for (Cat cat : Cat.values()) {
            List<Garment> list = new ArrayList<>();
            for (Garment g : store.wardrobe) if (g.cat == cat) list.add(g);
            if (list.isEmpty()) continue;
            TextView h = text(cat.label.toUpperCase(Locale.ROOT), 12, MUTED);
            h.setLetterSpacing(0.08f);
            content.addView(h, margins(-1, -2, dp(4), dp(20), 0, dp(6)));
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(rounded(CARD, 18, 0));
            card.setPadding(dp(16), dp(6), dp(16), dp(6));
            for (int i = 0; i < list.size(); i++) {
                if (i > 0) {
                    View l = new View(this);
                    l.setBackgroundColor(LINE);
                    card.addView(l, new LinearLayout.LayoutParams(-1, dp(1)));
                }
                card.addView(garmentRow(list.get(i)));
            }
            content.addView(card);
        }
    }

    private View garmentRow(Garment g) {
        LinearLayout r = row();
        r.setPadding(0, dp(12), 0, dp(12));
        r.addView(swatch(g.color, 22), margins(dp(22), dp(22), 0, 0, dp(14), 0));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(text(g.name + (g.qty > 1 ? "  ×" + g.qty : ""), 15, TEXT));
        String status;
        if (!g.active) status = "Fuera de las combinaciones";
        else if (g.washEvery == 0) status = "No se lava · puesta " + g.totalWears + " veces";
        else {
            int left = g.remaining(g.usedSinceWash);
            status = (left > 0 ? "Quedan " + left + " usos limpios" : "En el cesto") + " · puesta " + g.totalWears + " veces";
        }
        col.addView(text(status, 12, g.active && g.washEvery > 0 && g.remaining(g.usedSinceWash) <= 0 ? WARN : MUTED));
        r.addView(col, new LinearLayout.LayoutParams(0, -2, 1));
        r.setAlpha(g.active ? 1f : 0.5f);
        r.setOnClickListener(v -> editGarment(g));
        return r;
    }

    private void editGarment(Garment existing) {
        boolean isNew = existing == null;
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(22), dp(8), dp(22), 0);

        EditText name = new EditText(this);
        name.setHint("Nombre");
        name.setText(isNew ? "" : existing.name);
        form.addView(label("Nombre"));
        form.addView(name);

        Spinner cat = spinner(labels(Cat.values()), isNew ? 0 : existing.cat.ordinal());
        form.addView(label("Tipo"));
        form.addView(cat);

        Spinner use = spinner(labels(Use.values()), isNew ? 0 : existing.use.ordinal());
        form.addView(label("Para"));
        form.addView(use);

        Spinner level = spinner(LEVELS, isNew ? 1 : existing.level);
        form.addView(label("Estilo"));
        form.addView(level);

        form.addView(label("Color"));
        final int[] color = {isNew ? PALETTE[0] : existing.color};
        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(6);
        List<View> dots = new ArrayList<>();
        for (int c : PALETTE) {
            View dot = new View(this);
            dot.setBackground(dotDrawable(c, c == color[0]));
            dot.setOnClickListener(v -> {
                color[0] = c;
                for (int k = 0; k < dots.size(); k++) dots.get(k).setBackground(dotDrawable(PALETTE[k], PALETTE[k] == c));
            });
            dots.add(dot);
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = dp(34);
            lp.height = dp(34);
            lp.setMargins(dp(4), dp(4), dp(4), dp(4));
            grid.addView(dot, lp);
        }
        form.addView(grid);

        EditText qty = number(isNew ? 1 : existing.qty);
        form.addView(label("Unidades iguales"));
        form.addView(qty);

        EditText wash = number(isNew ? 1 : existing.washEvery);
        form.addView(label("Usos antes de lavar (0 = no se lava)"));
        form.addView(wash);

        CheckBox active = new CheckBox(this);
        active.setText("Entra en las combinaciones");
        active.setChecked(isNew || existing.active);
        form.addView(active, margins(-1, -2, 0, dp(10), 0, dp(10)));

        ScrollView sv = new ScrollView(this);
        sv.addView(form);
        AlertDialog.Builder b = new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle(isNew ? "Nueva prenda" : "Editar prenda")
                .setView(sv)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Guardar", (dlg, w) -> {
                    String n = name.getText().toString().trim();
                    if (n.isEmpty()) {
                        toast("La prenda necesita un nombre");
                        return;
                    }
                    Garment g = isNew
                            ? new Garment(newId(n), n, Cat.CAMISETA, Use.INFORMAL, color[0], 1, 1)
                            : existing;
                    g.name = n;
                    g.cat = Cat.values()[cat.getSelectedItemPosition()];
                    g.use = Use.values()[use.getSelectedItemPosition()];
                    g.level = level.getSelectedItemPosition();
                    g.color = color[0];
                    g.qty = Math.max(1, parse(qty, 1));
                    g.washEvery = Math.max(0, parse(wash, 1));
                    g.active = active.isChecked();
                    if (isNew) store.wardrobe.add(g);
                    replanAll(false);
                });
        if (!isNew) {
            b.setNeutralButton("Borrar", (dlg, w) -> new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                    .setTitle("¿Borrar " + existing.name + "?")
                    .setPositiveButton("Borrar", (d2, w2) -> {
                        store.wardrobe.remove(existing);
                        replanAll(false);
                    })
                    .setNegativeButton("Cancelar", null)
                    .show());
        }
        b.show();
    }

    private String newId(String name) {
        String base = Normalizer.normalize(name.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
        String id = base;
        for (int i = 2; store.garment(id) != null; i++) id = base + "-" + i;
        return id;
    }

    // ---------- Ajustes ----------

    private void renderSettings() {
        title("Ajustes");

        content.addView(label("Día de colada"));
        String[] days = new String[8];
        for (int i = 0; i < 7; i++) days[i] = WEEKDAYS[i].substring(0, 1).toUpperCase(Locale.ROOT) + WEEKDAYS[i].substring(1);
        days[7] = "Solo a mano";
        int sel = store.settings.laundryDay < 0 ? 7 : store.settings.laundryDay;
        Spinner laundry = spinner(days, sel);
        onPick(laundry, pos -> {
            int v = pos == 7 ? -1 : pos;
            if (v == store.settings.laundryDay) return;
            store.settings.laundryDay = v;
            replanAll(false);
        });
        content.addView(laundry);

        content.addView(label("Semanas sin repetir un conjunto"));
        String[] weeks = {"1", "2", "3", "4", "5", "6", "7", "8"};
        Spinner rep = spinner(weeks, store.settings.noRepeatWeeks - 1);
        onPick(rep, pos -> {
            if (pos + 1 == store.settings.noRepeatWeeks) return;
            store.settings.noRepeatWeeks = pos + 1;
            replanAll(false);
        });
        content.addView(rep);

        TextView how = text("Cómo decide", 17, TEXT);
        how.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        content.addView(how, margins(-1, -2, 0, dp(28), 0, dp(8)));
        String[] rules = {
                "Solo usa ropa limpia hasta el día de colada. Los días de trabajo reservan su ropa primero.",
                "Elige antes las prendas que menos te has puesto, para que uses todo el armario.",
                "No repite un conjunto de las últimas semanas ni la misma prenda dos días seguidos si puede evitarlo.",
                "Frío: jersey y chaqueta. Templado: chaqueta o americana. Calor: sin capas.",
                "El jersey contrasta con lo que lleva debajo y la chaqueta con lo que cubre.",
                "La americana va sola sobre camisa o camiseta oscura, y nunca con deportivas.",
                "Los días de trabajo siguen tu guía formal fija.",
        };
        for (String r : rules) content.addView(text("·  " + r, 14, MUTED), margins(-1, -2, 0, dp(4), 0, dp(4)));

        int version = 0;
        try {
            version = getPackageManager().getPackageInfo(getPackageName(), 0).versionCode;
        } catch (Exception ignored) {
            // El propio paquete siempre existe.
        }
        content.addView(text("Versión " + version, 13, MUTED), margins(-1, -2, 0, dp(28), 0, dp(8)));
        LinearLayout r = row();
        r.addView(pill("Buscar actualización", false, v -> checkUpdate(true)));
        content.addView(r);
    }

    // ---------- Actualización automática (mismo sistema que Telelink) ----------

    private static HttpURLConnection get(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(10000);
        c.setReadTimeout(20000);
        c.setInstanceFollowRedirects(true);
        c.setUseCaches(false);
        return c;
    }

    /** Mira si hay una compilación más nueva en GitHub. */
    private void checkUpdate(boolean manual) {
        new Thread(() -> {
            try {
                int mine = getPackageManager().getPackageInfo(getPackageName(), 0).versionCode;
                HttpURLConnection c = get(RELEASE + "version.txt");
                if (c.getResponseCode() != 200) throw new IOException("HTTP " + c.getResponseCode());
                byte[] buf = new byte[32];
                InputStream in = c.getInputStream();
                int n = in.read(buf);
                in.close();
                if (n <= 0) throw new IOException("version.txt vacío");
                final int remote = Integer.parseInt(new String(buf, 0, n, "UTF-8").trim());
                if (remote <= mine) {
                    if (manual) ui.post(() -> toast("Tienes la última versión"));
                    return;
                }
                ui.post(() -> {
                    if (isFinishing()) return;
                    new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                            .setTitle("Hay una versión nueva")
                            .setMessage("Tienes la " + mine + " y está disponible la " + remote + ".")
                            .setPositiveButton("Actualizar", (d, w) -> downloadUpdate())
                            .setNegativeButton("Ahora no", null)
                            .show();
                });
            } catch (Exception e) {
                // Sin conexión o sin versión publicada: se vuelve a mirar la próxima vez.
                if (manual) ui.post(() -> toast("No se pudo comprobar: " + e.getMessage()));
            }
        }, "auto-outfit-update").start();
    }

    private void downloadUpdate() {
        toast("Descargando la actualización…");
        new Thread(() -> {
            try {
                HttpURLConnection c = get(RELEASE + "AutoOutfit.apk");
                if (c.getResponseCode() != 200) throw new IOException("HTTP " + c.getResponseCode());
                PackageInstaller installer = getPackageManager().getPackageInstaller();
                PackageInstaller.SessionParams params =
                        new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
                int id = installer.createSession(params);
                PackageInstaller.Session session = installer.openSession(id);
                try {
                    OutputStream out = session.openWrite("auto-outfit.apk", 0, -1);
                    InputStream in = c.getInputStream();
                    byte[] buf = new byte[65536];
                    int r;
                    while ((r = in.read(buf)) > 0) out.write(buf, 0, r);
                    session.fsync(out);
                    out.close();
                    in.close();

                    Intent back = new Intent(this, MainActivity.class).setAction(INSTALL);
                    int flags = PendingIntent.FLAG_UPDATE_CURRENT
                            | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
                    PendingIntent pi = PendingIntent.getActivity(this, 2, back, flags);
                    session.commit(pi.getIntentSender());
                } finally {
                    session.close();
                }
            } catch (final Exception e) {
                ui.post(() -> toast("No se pudo actualizar: " + e.getMessage()));
            }
        }, "auto-outfit-download").start();
    }

    /** Android devuelve aquí el resultado de la instalación; lo normal es que pida confirmación. */
    private void onInstallResult(Intent intent) {
        int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent confirm = intent.getParcelableExtra(Intent.EXTRA_INTENT);
            if (confirm != null) {
                try {
                    startActivity(confirm);
                } catch (Exception e) {
                    toast("No se pudo abrir el instalador");
                }
            }
        } else if (status != PackageInstaller.STATUS_SUCCESS) {
            String msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
            toast("Actualización cancelada" + (msg == null ? "" : ": " + msg));
        }
    }

    // ---------- Piezas de interfaz ----------

    private void title(String s) {
        TextView t = text(s, 30, TEXT);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        content.addView(t);
    }

    private void subtitle(String s) {
        content.addView(text(s, 14, MUTED), margins(-1, -2, 0, dp(6), 0, dp(14)));
    }

    private TextView label(String s) {
        TextView t = text(s, 13, MUTED);
        t.setPadding(0, dp(14), 0, dp(2));
        return t;
    }

    private TextView text(String s, int sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setLineSpacing(0, 1.15f);
        return t;
    }

    private LinearLayout row() {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        return r;
    }

    private TextView chip(String s, boolean on) {
        TextView t = text(s, 13, on ? BG : MUTED);
        t.setPadding(dp(12), dp(6), dp(12), dp(6));
        t.setBackground(rounded(on ? ACCENT : Color.TRANSPARENT, 14, on ? 0 : LINE));
        return t;
    }

    private TextView pill(String s, boolean primary, View.OnClickListener l) {
        TextView t = text(s, 14, primary ? BG : TEXT);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.setPadding(dp(18), dp(10), dp(18), dp(10));
        t.setBackground(rounded(primary ? ACCENT : CARD, 20, primary ? 0 : LINE));
        t.setOnClickListener(l);
        return t;
    }

    private View swatch(int rgb, int sizeDp) {
        View v = new View(this);
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(0xFF000000 | rgb);
        d.setStroke(dp(1), 0x33FFFFFF);
        v.setBackground(d);
        v.setMinimumWidth(dp(sizeDp));
        v.setMinimumHeight(dp(sizeDp));
        return v;
    }

    private GradientDrawable dotDrawable(int rgb, boolean selected) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(0xFF000000 | rgb);
        d.setStroke(dp(selected ? 3 : 1), selected ? ACCENT : 0x33FFFFFF);
        return d;
    }

    private GradientDrawable rounded(int fill, int radiusDp, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(radiusDp));
        if (stroke != 0) d.setStroke(dp(1), stroke);
        return d;
    }

    private Spinner spinner(String[] items, int selected) {
        Spinner s = new Spinner(this);
        ArrayAdapter<String> a = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, items);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        s.setAdapter(a);
        s.setSelection(selected, false);
        return s;
    }

    private interface Pick { void on(int position); }

    private void onPick(Spinner s, Pick p) {
        s.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) { p.on(position); }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    private static String[] labels(Enum<?>[] values) {
        String[] out = new String[values.length];
        for (int i = 0; i < values.length; i++) {
            Object v = values[i];
            if (v instanceof Cat) out[i] = ((Cat) v).label;
            else if (v instanceof Use) out[i] = ((Use) v).label;
            else out[i] = values[i].name();
        }
        return out;
    }

    private EditText number(int value) {
        EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_NUMBER);
        e.setText(String.valueOf(value));
        return e;
    }

    private static int parse(EditText e, int fallback) {
        try {
            return Integer.parseInt(e.getText().toString().trim());
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private LinearLayout.LayoutParams margins(int w, int h, int l, int t, int r, int b) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(w, h);
        lp.setMargins(l, t, r, b);
        return lp;
    }

    private View withMargin(View v, int l, int t, int r, int b) {
        v.setLayoutParams(margins(-1, -2, l, t, r, b));
        return v;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }
}
