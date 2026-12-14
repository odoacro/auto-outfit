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
import android.util.TypedValue;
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
    /**
     * Paleta Gruvbox. Cada pareja de texto y fondo supera 4,5:1 y cada borde de control 3:1 (WCAG 2.2 AA).
     * En modo claro el acento es el azul apagado de Gruvbox porque su verde agua no llega a 4,5:1.
     */
    private static final class Palette {
        final int bg, card, divider, border, text, muted, accent, onAccent, warn, swatchEdge;

        Palette(boolean dark) {
            if (dark) {
                bg = 0xFF282828; card = 0xFF3C3836; divider = 0xFF504945; border = 0xFF928374;
                text = 0xFFEBDBB2; muted = 0xFFBDAE93; accent = 0xFF8EC07C; onAccent = 0xFF282828;
                warn = 0xFFFABD2F; swatchEdge = border;
            } else {
                bg = 0xFFFBF1C7; card = 0xFFF2E5BC; divider = 0xFFD5C4A1; border = 0xFF7C6F64;
                text = 0xFF3C3836; muted = 0xFF665C54; accent = 0xFF076678; onAccent = 0xFFFBF1C7;
                warn = 0xFF9D0006; swatchEdge = border;
            }
        }
    }

    private Palette c;

    private static final String[] WEEKDAYS = {"lunes", "martes", "miércoles", "jueves", "viernes", "sábado", "domingo"};
    private static final String[] MONTHS = {"ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic"};
    private static final String[] LEVELS = {"Deportivo", "Diario", "Arreglado", "De vestir"};

    /** Colores que se pueden asignar a una prenda. */
    private static final int[] PALETTE = {
            0x1C1C1E, 0x45474C, 0x80838A, 0xC8CACE, 0xF2F2F0, 0x1E2B45,
            0x2E4A7A, 0x3F5F8A, 0x6F8DB3, 0xA9C4E4, 0xC6DDF0, 0x5B6340,
            0x8FA58C, 0x2F4A3A, 0x6B2A33, 0x5C4033, 0xB9A589, 0xA8865A,
    };
    private static final String[] PALETTE_NAMES = {
            "Negro", "Gris oscuro", "Gris", "Gris claro", "Blanco roto", "Azul marino",
            "Azul", "Vaquero medio", "Vaquero claro", "Azul claro", "Celeste", "Verde oliva",
            "Verde salvia", "Verde botella", "Burdeos", "Marrón", "Beis", "Camel",
    };

    private static final String RELEASE = "https://github.com/odoacro/auto-outfit/releases/download/latest/";

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Random rnd = new Random();
    private Store store;
    private LinearLayout content;
    private ScrollView scroll;
    private final TextView[] tabs = new TextView[3];
    private int tab;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        store = Store.load(this, today());
        setTheme(store.settings.dark ? R.style.AppDark : R.style.AppLight);
        c = new Palette(store.settings.dark);
        super.onCreate(savedInstanceState);
        if (savedInstanceState != null) tab = savedInstanceState.getInt("tab");
        buildShell();
        refreshDay();
        checkUpdate(false);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshDay();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("tab", tab);
    }

    /** Al abrir o volver a la app: apunta los días pasados y rellena los que falten. */
    private void refreshDay() {
        store.catchUp(today());
        boolean[] locked = new boolean[store.plan.size()];
        boolean any = false;
        for (int i = 0; i < locked.length; i++) {
            PlanDay d = store.plan.get(i);
            locked[i] = !d.items.isEmpty();
            any |= !locked[i];
        }
        if (any) plan(locked, new HashSet<>());
        store.save();
        render();
    }

    /** Planifica y guarda el conjunto de cada día como el de su clima actual. */
    private void plan(boolean[] locked, Set<String> avoid) {
        Planner.plan(store.wardrobe, store.plan, locked, store.history, store.settings, avoid, rnd);
        for (PlanDay d : store.plan) {
            if (!d.work && !d.items.isEmpty()) d.variants.put(d.climate.name(), new ArrayList<>(d.items));
        }
    }

    private void replanDay(int index, boolean different) {
        boolean[] locked = new boolean[store.plan.size()];
        java.util.Arrays.fill(locked, true);
        locked[index] = false;
        Set<String> avoid = new HashSet<>();
        PlanDay day = store.plan.get(index);
        if (different) {
            avoid.add(Planner.signature(day.items, Planner.index(store.wardrobe)));
            day.variants.clear();
        }
        plan(locked, avoid);
        store.save();
        render();
    }

    /** Tras la colada, rehace los días vacíos o con aviso y deja intactos los que ya estaban bien. */
    private void replanPending() {
        boolean[] locked = new boolean[store.plan.size()];
        for (int i = 0; i < locked.length; i++) {
            PlanDay d = store.plan.get(i);
            locked[i] = !d.items.isEmpty() && d.warning.isEmpty();
        }
        plan(locked, new HashSet<>());
        store.save();
        render();
    }

    private void replanAll(boolean different) {
        Set<String> avoid = new HashSet<>();
        if (different) {
            for (PlanDay d : store.plan) if (!d.worn) d.variants.clear();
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
        root.setBackgroundColor(c.bg);

        scroll = new ScrollView(this);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20), dp(28), dp(20), dp(24));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        View line = new View(this);
        line.setBackgroundColor(c.divider);
        root.addView(line, new LinearLayout.LayoutParams(-1, dp(1)));

        LinearLayout nav = new LinearLayout(this);
        nav.setBackgroundColor(c.bg);
        String[] names = {"Semana", "Armario", "Ajustes"};
        for (int i = 0; i < 3; i++) {
            final int t = i;
            TextView tv = text(names[i], 14, c.muted);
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
            tabs[i].setTextColor(i == tab ? c.accent : c.muted);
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
        card.setPadding(dp(16), dp(14), dp(16), dp(12));
        boolean isToday = d.day == today;
        card.setBackground(rounded(c.card, 18, isToday ? c.accent : 0));

        LinearLayout head = row();
        TextView name = text(dateLabel(d.day, today), 17, c.text);
        name.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        head.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
        if (d.worn) head.addView(text("✓ Puesto", 13, c.accent), margins(-2, -2, 0, 0, dp(10), 0));
        // Un día confirmado ya no se cambia: el clima y el trabajo solo se muestran.
        TextView work = chip("Trabajo", d.work);
        if (!d.worn) work.setOnClickListener(v -> toggleWork(index));
        head.addView(work);
        card.addView(head);

        // Los cuatro climas van en dos filas de dos para que quepan con cualquier tamaño de letra.
        Climate[] climates = Climate.values();
        LinearLayout chips = null;
        for (int k = 0; k < climates.length; k++) {
            Climate cl = climates[k];
            if (k % 2 == 0) {
                chips = row();
                card.addView(chips, margins(-1, -2, 0, dp(k == 0 ? 12 : 6), 0, 0));
            }
            TextView chip = chip(cl.label, d.climate == cl);
            chip.setPadding(dp(4), dp(6), dp(4), dp(6));
            chip.setMaxLines(1);
            chip.setEllipsize(android.text.TextUtils.TruncateAt.END);
            // Con letra grande del sistema, el texto se encoge para caber en su cuarto de fila.
            if (Build.VERSION.SDK_INT >= 26) {
                chip.setAutoSizeTextTypeUniformWithConfiguration(9, 13, 1, TypedValue.COMPLEX_UNIT_SP);
            }
            if (!d.worn) chip.setOnClickListener(v -> changeClimate(index, cl));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
            lp.setMargins(0, 0, k % 2 == 0 ? dp(6) : 0, 0);
            chips.addView(chip, lp);
        }
        View space = new View(this);
        card.addView(space, new LinearLayout.LayoutParams(-1, dp(8)));

        for (String id : d.items) {
            Garment g = store.garment(id);
            if (g == null) continue;
            card.addView(itemRow(g));
        }
        if (!d.note.isEmpty()) {
            TextView note = text(d.note, 13, c.muted);
            card.addView(note, margins(-1, -2, 0, dp(6), 0, 0));
        }
        if (!d.warning.isEmpty()) {
            TextView warn = text(d.warning, 13, c.warn);
            card.addView(warn, margins(-1, -2, 0, dp(6), 0, 0));
        }

        LinearLayout actions = row();
        actions.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
        if (d.worn) {
            actions.addView(link("Deshacer", v -> {
                store.unconfirm(d);
                store.save();
                render();
            }));
        } else {
            if (!d.work) actions.addView(link("Otra combinación", v -> replanDay(index, true)));
            if (isToday && !d.items.isEmpty()) {
                actions.addView(pill("Me lo he puesto", true, v -> {
                    store.confirm(d);
                    store.save();
                    render();
                }), margins(-2, -2, dp(12), 0, 0, 0));
            }
        }
        card.addView(actions, margins(-1, -2, 0, dp(10), 0, 0));
        if (d.work && !d.worn) {
            card.addView(text("La ropa de trabajo sigue tu guía formal.", 12, c.muted), margins(-1, -2, 0, dp(6), 0, 0));
        }
        return withMargin(card, 0, dp(12), 0, 0);
    }

    /**
     * Cambia el clima de un día. Si ya hubo un conjunto para ese clima y sigue cabiendo en la colada,
     * se recupera; si no, se conserva la ropa base y solo cambian las capas.
     */
    private void changeClimate(int index, Climate climate) {
        PlanDay d = store.plan.get(index);
        if (d.climate == climate) return;
        if (!d.work && !d.items.isEmpty()) d.variants.put(d.climate.name(), new ArrayList<>(d.items));
        d.climate = climate;
        if (d.work) {
            replanDay(index, false);
            return;
        }
        if (restoreVariant(index)) return;
        d.keep = new ArrayList<>(d.items);
        replanDay(index, false);
    }

    private void toggleWork(int index) {
        PlanDay d = store.plan.get(index);
        if (!d.work && !d.items.isEmpty()) d.variants.put(d.climate.name(), new ArrayList<>(d.items));
        d.work = !d.work;
        if (!d.work && restoreVariant(index)) return;
        replanDay(index, false);
    }

    private boolean restoreVariant(int index) {
        PlanDay d = store.plan.get(index);
        List<String> saved = d.variants.get(d.climate.name());
        if (saved == null || !Planner.fits(store.wardrobe, store.plan, index, saved, store.settings)) return false;
        d.items.clear();
        d.items.addAll(saved);
        d.note = "";
        d.warning = "";
        for (String id : saved) {
            Garment g = store.garment(id);
            if (g != null && g.cat == Cat.CAMISA) d.note = "Camisa por dentro.";
        }
        store.save();
        render();
        return true;
    }

    private View itemRow(Garment g) {
        LinearLayout r = row();
        r.setPadding(0, dp(4), 0, dp(4));
        r.addView(icon(g, 40), margins(dp(40), dp(40), 0, 0, dp(12), 0));
        r.addView(text(g.name, 15, c.text), new LinearLayout.LayoutParams(0, -2, 1));
        return r;
    }

    /** Silueta de la prenda sobre una baldosa del color de fondo, para que destaque dentro de la tarjeta. */
    private View icon(Garment g, int sizeDp) {
        View v = new View(this);
        GarmentIcon drawable = new GarmentIcon(g.cat, g.color, c.border);
        int pad = dp(4);
        android.graphics.drawable.LayerDrawable tile = new android.graphics.drawable.LayerDrawable(
                new android.graphics.drawable.Drawable[] {rounded(c.bg, 10, 0), drawable});
        tile.setLayerInset(1, pad, pad, pad, pad);
        v.setBackground(tile);
        v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        v.setMinimumWidth(dp(sizeDp));
        v.setMinimumHeight(dp(sizeDp));
        return v;
    }

    private TextView link(String s, View.OnClickListener l) {
        TextView t = text(s, 14, c.accent);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.setPadding(dp(8), dp(10), dp(8), dp(10));
        t.setMinHeight(dp(40));
        t.setGravity(Gravity.CENTER);
        t.setOnClickListener(l);
        return t;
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
        actions.addView(pill("He puesto la colada", true, v -> new AlertDialog.Builder(this)
                .setTitle("¿Colada hecha?")
                .setMessage("Toda la ropa vuelve a contar como limpia.")
                .setPositiveButton("Sí", (dlg, w) -> {
                    store.washAll();
                    replanPending();
                })
                .setNegativeButton("No", null)
                .show()), margins(-2, -2, 0, 0, dp(8), 0));
        actions.addView(pill("Añadir prenda", false, v -> editGarment(null)));
        content.addView(actions, margins(-1, -2, 0, dp(4), 0, dp(8)));

        for (Cat cat : Cat.values()) {
            List<Garment> list = new ArrayList<>();
            for (Garment g : store.wardrobe) if (g.cat == cat) list.add(g);
            if (list.isEmpty()) continue;
            TextView h = text(cat.label.toUpperCase(Locale.ROOT), 12, c.muted);
            h.setLetterSpacing(0.08f);
            content.addView(h, margins(-1, -2, dp(4), dp(20), 0, dp(6)));
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(rounded(c.card, 18, 0));
            card.setPadding(dp(16), dp(6), dp(16), dp(6));
            for (int i = 0; i < list.size(); i++) {
                if (i > 0) {
                    View l = new View(this);
                    l.setBackgroundColor(c.divider);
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
        View sw = icon(g, 40);
        // Solo se atenúa la silueta: el texto conserva su contraste y «Fuera de las combinaciones» indica el estado.
        sw.setAlpha(g.active ? 1f : 0.4f);
        r.addView(sw, margins(dp(40), dp(40), 0, 0, dp(14), 0));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(text(g.name + (g.qty > 1 ? "  ×" + g.qty : ""), 15, c.text));
        String status;
        if (!g.active) status = "Fuera de las combinaciones";
        else if (g.washEvery == 0) status = "No se lava · puesta " + g.totalWears + " veces";
        else {
            int left = g.remaining(g.usedSinceWash);
            status = (left > 0 ? "Quedan " + left + " usos limpios" : "En el cesto") + " · puesta " + g.totalWears + " veces";
        }
        col.addView(text(status, 12, g.active && g.washEvery > 0 && g.remaining(g.usedSinceWash) <= 0 ? c.warn : c.muted));
        r.addView(col, new LinearLayout.LayoutParams(0, -2, 1));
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
        for (int k0 = 0; k0 < PALETTE.length; k0++) {
            int rgb = PALETTE[k0];
            View dot = new View(this);
            dot.setBackground(dotDrawable(rgb, rgb == color[0]));
            dot.setContentDescription(PALETTE_NAMES[k0]);
            dot.setOnClickListener(v -> {
                color[0] = rgb;
                for (int k = 0; k < dots.size(); k++) dots.get(k).setBackground(dotDrawable(PALETTE[k], PALETTE[k] == rgb));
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

        CheckBox rain = new CheckBox(this);
        rain.setText("Calzado solo para lluvia");
        rain.setChecked(!isNew && existing.rain);
        form.addView(rain, margins(-1, -2, 0, dp(10), 0, 0));
        // La casilla solo tiene sentido para el calzado.
        rain.setVisibility(cat.getSelectedItemPosition() == Cat.CALZADO.ordinal() ? View.VISIBLE : View.GONE);
        onPick(cat, pos -> rain.setVisibility(pos == Cat.CALZADO.ordinal() ? View.VISIBLE : View.GONE));

        CheckBox active = new CheckBox(this);
        active.setText("Entra en las combinaciones");
        active.setChecked(isNew || existing.active);
        form.addView(active, margins(-1, -2, 0, dp(10), 0, dp(10)));

        ScrollView sv = new ScrollView(this);
        sv.addView(form);
        AlertDialog.Builder b = new AlertDialog.Builder(this)
                .setTitle(isNew ? "Nueva prenda" : "Editar prenda")
                .setView(sv)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Guardar", null);
        if (!isNew) {
            b.setNeutralButton("Borrar", (dlg, w) -> new AlertDialog.Builder(this)
                    .setTitle("¿Borrar " + existing.name + "?")
                    .setPositiveButton("Borrar", (d2, w2) -> {
                        store.wardrobe.remove(existing);
                        replanAll(false);
                    })
                    .setNegativeButton("Cancelar", null)
                    .show());
        }
        AlertDialog dialog = b.show();
        // Guardar se maneja aquí para que un nombre vacío no cierre el diálogo y se pierda lo escrito.
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                    String n = name.getText().toString().trim();
                    if (n.isEmpty()) {
                        name.setError("Escribe un nombre");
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
                    g.rain = rain.isChecked() && g.cat == Cat.CALZADO;
                    if (isNew) store.wardrobe.add(g);
                    dialog.dismiss();
                    replanAll(false);
                });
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

        content.addView(label("Tema"));
        LinearLayout theme = row();
        String[] themes = {"Oscuro", "Claro"};
        for (int i = 0; i < 2; i++) {
            boolean dark = i == 0;
            TextView chip = chip(themes[i], store.settings.dark == dark);
            chip.setOnClickListener(v -> {
                if (store.settings.dark == dark) return;
                store.settings.dark = dark;
                store.save();
                recreate();
            });
            theme.addView(chip, margins(-2, -2, 0, dp(4), dp(8), 0));
        }
        content.addView(theme);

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

        TextView how = text("Cómo decide", 17, c.text);
        how.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        content.addView(how, margins(-1, -2, 0, dp(28), 0, dp(8)));
        String[] rules = {
                "Solo usa ropa limpia hasta el día de colada. Los días de trabajo reservan su ropa primero.",
                "Elige antes las prendas que menos te has puesto, para que uses todo el armario.",
                "No repite un conjunto de las últimas semanas ni la misma prenda dos días seguidos si puede evitarlo.",
                "Frío: jersey y chaqueta. Templado: chaqueta. Calor: sin capas. Lluvia: jersey, impermeable y el calzado de lluvia.",
                "El jersey contrasta con lo que lleva debajo y la chaqueta con lo que cubre.",
                "Los días de trabajo siguen tu guía formal fija, con cinturón y zapatos negros. Con frío añade el abrigo y la boina, y con lluvia el impermeable.",
                "La ropa marcada como formal (camisas Oxford, americana, abrigo, boina) solo sale los días de trabajo.",
                "Al cambiar el clima conserva la ropa base y cambia solo las capas.",
                "Solo cuentan como usos los días que confirmas con «Me lo he puesto».",
        };
        for (String r : rules) content.addView(text("·  " + r, 14, c.muted), margins(-1, -2, 0, dp(4), 0, dp(4)));

        int version = 0;
        try {
            version = getPackageManager().getPackageInfo(getPackageName(), 0).versionCode;
        } catch (Exception ignored) {
            // El propio paquete siempre existe.
        }
        content.addView(text("Versión " + version, 13, c.muted), margins(-1, -2, 0, dp(28), 0, dp(8)));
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
                    new AlertDialog.Builder(this)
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

                    // Receptor no exportado: ninguna otra app puede hacerse pasar por el instalador.
                    Intent back = new Intent(this, InstallReceiver.class);
                    int flags = PendingIntent.FLAG_UPDATE_CURRENT
                            | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
                    PendingIntent pi = PendingIntent.getBroadcast(this, 2, back, flags);
                    session.commit(pi.getIntentSender());
                } finally {
                    session.close();
                }
            } catch (final Exception e) {
                ui.post(() -> toast("No se pudo actualizar: " + e.getMessage()));
            }
        }, "auto-outfit-download").start();
    }

    // ---------- Piezas de interfaz ----------

    private void title(String s) {
        TextView t = text(s, 30, c.text);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        content.addView(t);
    }

    private void subtitle(String s) {
        content.addView(text(s, 14, c.muted), margins(-1, -2, 0, dp(6), 0, dp(14)));
    }

    private TextView label(String s) {
        TextView t = text(s, 13, c.muted);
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
        TextView t = text(s, 13, on ? c.onAccent : c.muted);
        t.setPadding(dp(12), dp(6), dp(12), dp(6));
        t.setBackground(rounded(on ? c.accent : Color.TRANSPARENT, 14, on ? 0 : c.border));
        // El lector de pantalla anuncia «seleccionado»: el estado no depende solo del color.
        t.setSelected(on);
        t.setMinHeight(dp(32));
        t.setGravity(Gravity.CENTER);
        return t;
    }

    private TextView pill(String s, boolean primary, View.OnClickListener l) {
        TextView t = text(s, 14, primary ? c.onAccent : c.text);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.setPadding(dp(18), dp(10), dp(18), dp(10));
        t.setBackground(rounded(primary ? c.accent : c.card, 20, primary ? 0 : c.border));
        t.setOnClickListener(l);
        return t;
    }

    private GradientDrawable dotDrawable(int rgb, boolean selected) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(0xFF000000 | rgb);
        d.setStroke(dp(selected ? 3 : 1), selected ? c.accent : c.swatchEdge);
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
