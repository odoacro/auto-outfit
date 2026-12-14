package app.autooutfit;

import android.content.Context;

import app.autooutfit.Model.Cat;
import app.autooutfit.Model.Climate;
import app.autooutfit.Model.Garment;
import app.autooutfit.Model.PlanDay;
import app.autooutfit.Model.Settings;
import app.autooutfit.Model.Use;
import app.autooutfit.Model.Worn;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Estado completo en un fichero JSON dentro de la app. Sobrevive a las actualizaciones porque cada APK
 * se instala encima del anterior con la misma firma; solo se pierde al desinstalar o borrar los datos.
 */
public final class Store {
    private static final String FILE = "estado.json";
    /** Formato del fichero. Un estado de otro formato se descarta y se empieza con el armario inicial. */
    private static final int VERSION = 3;
    /** Historial que se conserva: medio año basta para no repetir y pesa poco. */
    private static final int HISTORY_DAYS = 183;

    public final List<Garment> wardrobe = new ArrayList<>();
    public final List<PlanDay> plan = new ArrayList<>();
    public final List<Worn> history = new ArrayList<>();
    public final Settings settings = new Settings();
    /** Último día ya apuntado como puesto (y lavado, si tocaba). */
    public int lastProcessed;

    private final File file;

    private Store(File file) { this.file = file; }

    public static Store load(Context ctx, int today) {
        Store s = new Store(new File(ctx.getFilesDir(), FILE));
        if (!s.file.exists()) {
            s.wardrobe.addAll(Model.seed());
            s.lastProcessed = today - 1;
            return s;
        }
        try {
            JSONObject o = new JSONObject(readAll(s.file));
            if (o.getInt("version") != VERSION) {
                s.wardrobe.addAll(Model.seed());
                s.lastProcessed = today - 1;
                return s;
            }
            s.read(o);
        } catch (IOException | JSONException e) {
            // Un estado ilegible no puede ocurrir salvo corrupción del almacenamiento: no se oculta.
            throw new IllegalStateException("No se pudo leer " + FILE, e);
        }
        return s;
    }

    public void save() {
        File tmp = new File(file.getPath() + ".tmp");
        try (FileOutputStream out = new FileOutputStream(tmp)) {
            out.write(toJson().toString().getBytes(StandardCharsets.UTF_8));
            out.getFD().sync();
        } catch (IOException | JSONException e) {
            throw new IllegalStateException("No se pudo guardar " + FILE, e);
        }
        if (!tmp.renameTo(file)) throw new IllegalStateException("No se pudo reemplazar " + FILE);
    }

    /**
     * Aplica la colada de los días de colada ya pasados y deja el plan con los siete días que empiezan
     * hoy. Solo cuentan como puestos los días confirmados, que se apuntaron al confirmarlos.
     */
    public void catchUp(int today) {
        for (int d = lastProcessed + 1; d < today; d++) {
            if (PlanDay.weekday(d) == settings.laundryDay) Planner.laundry(wardrobe);
        }
        if (today - 1 > lastProcessed) lastProcessed = today - 1;
        plan.removeIf(p -> p.day < today);
        history.removeIf(w -> w.day < today - HISTORY_DAYS);
        for (int d = today; d < today + 7; d++) {
            if (find(d) == null) plan.add(new PlanDay(d));
        }
        plan.sort((a, b) -> Integer.compare(a.day, b.day));
    }

    public PlanDay find(int day) {
        for (PlanDay p : plan) if (p.day == day) return p;
        return null;
    }

    /** Apunta el conjunto del día como puesto. */
    public void confirm(PlanDay d) {
        d.worn = true;
        Planner.wear(wardrobe, d);
        history.add(new Worn(d.day, Planner.signature(d.items, Planner.index(wardrobe)), new ArrayList<>(d.items)));
    }

    public void unconfirm(PlanDay d) {
        d.worn = false;
        Planner.unwear(wardrobe, d);
        history.removeIf(w -> w.day == d.day);
    }

    /** Colada a mano: todo queda limpio salvo lo que ya se confirmó hoy, que sigue puesto. */
    public void washAll() {
        Planner.laundry(wardrobe);
        Map<String, Garment> byId = Planner.index(wardrobe);
        for (PlanDay d : plan) {
            if (!d.worn) continue;
            for (String id : d.items) {
                Garment g = byId.get(id);
                if (g != null) g.usedSinceWash++;
            }
        }
    }

    public Garment garment(String id) {
        for (Garment g : wardrobe) if (g.id.equals(id)) return g;
        return null;
    }

    // ---------- JSON ----------

    private JSONObject toJson() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("version", VERSION);
        o.put("lastProcessed", lastProcessed);
        o.put("laundryDay", settings.laundryDay);
        o.put("noRepeatWeeks", settings.noRepeatWeeks);
        o.put("dark", settings.dark);
        JSONArray w = new JSONArray();
        for (Garment g : wardrobe) {
            JSONObject j = new JSONObject();
            j.put("id", g.id);
            j.put("name", g.name);
            j.put("cat", g.cat.name());
            j.put("use", g.use.name());
            j.put("color", g.color);
            j.put("qty", g.qty);
            j.put("washEvery", g.washEvery);
            j.put("usedSinceWash", g.usedSinceWash);
            j.put("totalWears", g.totalWears);
            j.put("active", g.active);
            j.put("level", g.level);
            j.put("rain", g.rain);
            w.put(j);
        }
        o.put("wardrobe", w);
        JSONArray p = new JSONArray();
        for (PlanDay d : plan) {
            JSONObject j = new JSONObject();
            j.put("day", d.day);
            j.put("climate", d.climate.name());
            j.put("work", d.work);
            j.put("items", new JSONArray(d.items));
            j.put("note", d.note);
            j.put("warning", d.warning);
            j.put("worn", d.worn);
            JSONObject v = new JSONObject();
            for (Map.Entry<String, List<String>> e : d.variants.entrySet()) v.put(e.getKey(), new JSONArray(e.getValue()));
            j.put("variants", v);
            p.put(j);
        }
        o.put("plan", p);
        JSONArray h = new JSONArray();
        for (Worn x : history) {
            JSONObject j = new JSONObject();
            j.put("day", x.day);
            j.put("signature", x.signature);
            j.put("items", new JSONArray(x.items));
            h.put(j);
        }
        o.put("history", h);
        return o;
    }

    private void read(JSONObject o) throws JSONException {
        lastProcessed = o.getInt("lastProcessed");
        settings.laundryDay = o.getInt("laundryDay");
        settings.noRepeatWeeks = o.getInt("noRepeatWeeks");
        settings.dark = o.getBoolean("dark");
        JSONArray w = o.getJSONArray("wardrobe");
        for (int i = 0; i < w.length(); i++) {
            JSONObject j = w.getJSONObject(i);
            Garment g = new Garment(j.getString("id"), j.getString("name"), Cat.valueOf(j.getString("cat")),
                    Use.valueOf(j.getString("use")), j.getInt("color"), j.getInt("qty"), j.getInt("washEvery"));
            g.usedSinceWash = j.getInt("usedSinceWash");
            g.totalWears = j.getInt("totalWears");
            g.active = j.getBoolean("active");
            g.level = j.getInt("level");
            g.rain = j.getBoolean("rain");
            wardrobe.add(g);
        }
        JSONArray p = o.getJSONArray("plan");
        for (int i = 0; i < p.length(); i++) {
            JSONObject j = p.getJSONObject(i);
            PlanDay d = new PlanDay(j.getInt("day"));
            d.climate = Climate.valueOf(j.getString("climate"));
            d.work = j.getBoolean("work");
            JSONArray items = j.getJSONArray("items");
            for (int k = 0; k < items.length(); k++) d.items.add(items.getString(k));
            d.note = j.getString("note");
            d.warning = j.getString("warning");
            d.worn = j.getBoolean("worn");
            JSONObject v = j.getJSONObject("variants");
            Iterator<String> keys = v.keys();
            while (keys.hasNext()) {
                String k = keys.next();
                JSONArray a = v.getJSONArray(k);
                List<String> ids = new ArrayList<>();
                for (int n = 0; n < a.length(); n++) ids.add(a.getString(n));
                d.variants.put(k, ids);
            }
            plan.add(d);
        }
        JSONArray h = o.getJSONArray("history");
        for (int i = 0; i < h.length(); i++) {
            JSONObject j = h.getJSONObject(i);
            JSONArray items = j.getJSONArray("items");
            List<String> ids = new ArrayList<>();
            for (int k = 0; k < items.length(); k++) ids.add(items.getString(k));
            history.add(new Worn(j.getInt("day"), j.getString("signature"), ids));
        }
    }

    private static String readAll(File f) throws IOException {
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] buf = new byte[(int) f.length()];
            int off = 0;
            while (off < buf.length) {
                int r = in.read(buf, off, buf.length - off);
                if (r < 0) break;
                off += r;
            }
            return new String(buf, 0, off, StandardCharsets.UTF_8);
        }
    }
}
