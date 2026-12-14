package app.autooutfit;

import app.autooutfit.Model.Cat;
import app.autooutfit.Model.Climate;
import app.autooutfit.Model.Garment;
import app.autooutfit.Model.PlanDay;
import app.autooutfit.Model.Settings;
import app.autooutfit.Model.Worn;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Decide los conjuntos de cada día.
 *
 * Reglas: solo usa ropa limpia hasta el día de colada, reserva primero la ropa de los días de trabajo,
 * prefiere las prendas menos usadas, no repite un conjunto de las últimas semanas y exige que las capas
 * superpuestas contrasten y que el estilo de las prendas sea parecido.
 */
public final class Planner {
    private Planner() {}

    /** Plantilla formal por día de la semana (lunes a viernes), copiada de la guía minimalista de trabajo. */
    static final String[][] WORK = {
            {"americana-marino", "camisa-celeste-rayas", "pantalon-marino"},
            {"jersey-gris-oscuro", "camisa-azul-claro", "pantalon-gris"},
            {"americana-marino", "camisa-azul-oscuro", "pantalon-marino"},
            {"americana-marino", "camisa-azul-claro", "pantalon-gris"},
            {"jersey-azul-oscuro", "camisa-celeste-rayas", "pantalon-marino"},
    };
    static final String[] WORK_ALWAYS = {"zapatos-negros", "cinturon-negro"};

    /** Puntos de penalización. El uso acumulado de cada prenda suma uno por cada vez que se puso. */
    private static final double REPEAT = 40, SAME_AS_YESTERDAY = 4, NOISE = 3;

    /**
     * Rellena los días no bloqueados. {@code days} va en orden y empieza hoy; los días bloqueados
     * conservan su ropa pero cuentan para la colada. Los días confirmados siempre quedan bloqueados.
     * {@code avoid} son conjuntos que no se deben dar.
     */
    public static void plan(List<Garment> wardrobe, List<PlanDay> days, boolean[] locked,
                            List<Worn> history, Settings s, Set<String> avoid, Random rnd) {
        for (int i = 0; i < days.size(); i++) locked[i] |= days.get(i).worn;
        Map<String, Garment> byId = index(wardrobe);
        Map<String, Integer> used = new HashMap<>();
        Map<String, Integer> totals = new HashMap<>();
        for (Garment g : wardrobe) {
            used.put(g.id, g.usedSinceWash);
            totals.put(g.id, g.totalWears);
        }

        // Lo que se llevó ayer, que ya no está en el plan, para no repetir prenda hoy.
        List<String> beforeFirst = new ArrayList<>();
        for (Worn w : history) if (!days.isEmpty() && w.day == days.get(0).day - 1) beforeFirst = w.items;

        Set<String> recent = new HashSet<>(avoid);
        int from = days.isEmpty() ? 0 : days.get(0).day - s.noRepeatWeeks * 7;
        for (Worn w : history) if (w.day >= from) recent.add(w.signature);

        // Firmas de los días que no se van a tocar, para no duplicarlas dentro de la misma semana.
        for (int i = 0; i < days.size(); i++) {
            if (locked[i]) recent.add(signature(days.get(i).items, byId));
        }

        int start = 0;
        while (start < days.size()) {
            int end = start;
            while (end < days.size() - 1 && days.get(end).weekday() != s.laundryDay) end++;
            planPeriod(byId, wardrobe, days, locked, start, end, used, totals, recent, beforeFirst, rnd);
            boolean washed = days.get(end).weekday() == s.laundryDay;
            if (washed) for (String id : used.keySet()) used.put(id, 0);
            start = end + 1;
        }
    }

    private static void planPeriod(Map<String, Garment> byId, List<Garment> wardrobe, List<PlanDay> days,
                                   boolean[] locked, int start, int end, Map<String, Integer> used,
                                   Map<String, Integer> totals, Set<String> recent, List<String> beforeFirst,
                                   Random rnd) {
        // 1. Días fijos y días de trabajo: su ropa se reserva antes de elegir la del resto.
        for (int i = start; i <= end; i++) {
            PlanDay d = days.get(i);
            if (!locked[i] && d.work) work(byId, d, used);
            // Lo confirmado ya está sumado en los contadores del armario.
            if ((locked[i] || d.work) && !d.worn) consume(d.items, used, totals);
        }
        // 2. Días de diario, en orden, con lo que queda limpio.
        for (int i = start; i <= end; i++) {
            PlanDay d = days.get(i);
            if (locked[i] || d.work) continue;
            List<String> yesterday = i > 0 ? days.get(i - 1).items : beforeFirst;
            casual(byId, wardrobe, d, used, totals, recent, yesterday, rnd);
            consume(d.items, used, totals);
            if (!d.items.isEmpty()) recent.add(signature(d.items, byId));
        }
    }

    private static void work(Map<String, Garment> byId, PlanDay d, Map<String, Integer> used) {
        d.items.clear();
        d.note = "Camisa por dentro.";
        d.warning = "";
        int wd = d.weekday();
        String[] base = WORK[wd < 5 ? wd : (wd == 5 ? 0 : 2)]; // sábado como lunes, domingo como miércoles
        List<String> missing = new ArrayList<>(), dirty = new ArrayList<>();
        Garment rain = d.climate == Climate.LLUVIA ? first(byId.values(), used, Cat.IMPERMEABLE) : null;
        for (String id : concat(base, WORK_ALWAYS)) {
            Garment g = byId.get(id);
            if (g == null || !g.active) {
                missing.add(id);
                continue;
            }
            boolean layer = g.cat == Cat.AMERICANA || g.cat == Cat.JERSEY;
            // Con lluvia, la americana se queda en casa si hay impermeable: va encima de todo.
            if (g.cat == Cat.AMERICANA && rain != null) continue;
            if (layer && d.climate == Climate.CALOR) continue;
            if (g.remaining(used.get(id)) <= 0) dirty.add(g.name);
            d.items.add(id);
        }
        if (d.climate == Climate.FRIO) {
            Garment coat = first(byId.values(), used, Cat.ABRIGO);
            if (coat == null) {
                d.note += " No tienes abrigo formal activo: con mucho frío, añade la chaqueta de campo al salir.";
            } else {
                d.items.add(coat.id);
                Garment hat = first(byId.values(), used, Cat.SOMBRERO);
                if (hat != null) d.items.add(hat.id);
            }
        } else if (d.climate == Climate.LLUVIA) {
            if (rain != null) d.items.add(rain.id);
            else d.note += " No tienes impermeable activo: llevas la americana.";
        }
        if (!missing.isEmpty()) d.warning = "Faltan prendas de la guía formal: " + join(", ", missing) + ".";
        else if (!dirty.isEmpty()) d.warning = "Toca lavar antes: " + join(", ", dirty) + ".";
    }

    private static void casual(Map<String, Garment> byId, List<Garment> wardrobe, PlanDay d, Map<String, Integer> used,
                               Map<String, Integer> totals, Set<String> recent, List<String> yesterday,
                               Random rnd) {
        d.items.clear();
        d.note = "";
        d.warning = "";

        List<Garment> tops = pick(wardrobe, used, Cat.CAMISETA, Cat.CAMISA);
        List<Garment> bottoms = pick(wardrobe, used, Cat.PANTALON);
        List<Garment> shoes = rainShoes(pick(wardrobe, used, Cat.CALZADO), d.climate == Climate.LLUVIA);
        List<Garment> belts = pick(wardrobe, used, Cat.CINTURON);
        boolean kept = !d.keep.isEmpty();
        if (kept) {
            // Al cambiar de clima se conserva la base y solo cambian las capas, si sigue limpia.
            tops = keepOnly(tops, d.keep);
            bottoms = keepOnly(bottoms, d.keep);
            shoes = keepOnly(shoes, d.keep);
            belts = keepOnly(belts, d.keep);
            d.keep = new ArrayList<>();
        }
        List<Garment> jerseys = new ArrayList<>(), outers = new ArrayList<>();
        String overused = "";
        if (d.climate == Climate.FRIO || d.climate == Climate.LLUVIA) {
            jerseys = pick(wardrobe, used, Cat.JERSEY);
            if (jerseys.isEmpty()) {
                // El jersey no toca la piel: antes que dejar el día sin conjunto, se repite uno y se avisa.
                jerseys = pick(wardrobe, null, Cat.JERSEY);
                overused += "Repites jersey por encima de su límite de lavado: con tus jerséis no llegas a la colada. ";
            }
            outers = pick(wardrobe, used, d.climate == Climate.LLUVIA ? Cat.IMPERMEABLE : Cat.CHAQUETA);
            if (outers.isEmpty() && d.climate == Climate.LLUVIA) {
                outers = pick(wardrobe, used, Cat.CHAQUETA);
                if (!outers.isEmpty()) overused += "No tienes impermeable activo: llevas la chaqueta. ";
            }
        } else if (d.climate == Climate.TEMPLADO) {
            outers = pick(wardrobe, used, Cat.CHAQUETA, Cat.AMERICANA);
        }

        List<String> empty = new ArrayList<>();
        if (tops.isEmpty()) empty.add("camisetas o camisas");
        if (bottoms.isEmpty()) empty.add("pantalones");
        if (shoes.isEmpty()) empty.add("calzado");
        if ((d.climate == Climate.FRIO || d.climate == Climate.LLUVIA) && jerseys.isEmpty()) empty.add("jerséis");
        if (d.climate != Climate.CALOR && outers.isEmpty()) empty.add("chaquetas");
        if (!empty.isEmpty()) {
            d.warning = "No queda ropa limpia de: " + join(", ", empty) + ". Pon la colada.";
            return;
        }
        if (jerseys.isEmpty()) jerseys.add(null);
        if (outers.isEmpty()) outers.add(null);
        // Sin cinturón solo cuando ninguno combina con el resto del conjunto: va el último.
        belts.add(null);

        Set<String> yest = new HashSet<>(yesterday);
        double best = Double.MAX_VALUE;
        Garment[] choice = null;
        for (Garment top : tops)
            for (Garment jersey : jerseys)
                for (Garment outer : outers)
                    for (Garment bottom : bottoms)
                        for (Garment shoe : shoes) {
                            boolean belted = false;
                            for (Garment belt : belts) {
                                if (belt == null && belted) continue;
                                Garment[] o = {top, jersey, outer, bottom, shoe, belt};
                                if (!valid(o)) continue;
                                if (belt != null) belted = true;
                                double score = rnd.nextDouble() * NOISE;
                                for (Garment g : o) {
                                    if (g == null) continue;
                                    score += (double) totals.get(g.id) / g.qty;
                                    if (yest.contains(g.id)) score += SAME_AS_YESTERDAY;
                                }
                                if (recent.contains(signature(ids(o), byId))) score += REPEAT;
                                if (score < best) {
                                    best = score;
                                    choice = o;
                                }
                            }
                        }
        if (choice == null && kept) {
            // La base de antes no combina con las capas del nuevo clima: se elige el conjunto entero.
            casual(byId, wardrobe, d, used, totals, recent, yesterday, rnd);
            return;
        }
        if (choice == null) {
            d.warning = "Ninguna combinación limpia cumple las reglas. Pon la colada o revisa el armario.";
            return;
        }
        d.items.addAll(ids(choice));
        d.warning = overused.trim();
        // Gorro o boina de diario, si hay alguno activo: solo con frío o lluvia.
        if (d.climate == Climate.FRIO || d.climate == Climate.LLUVIA) {
            Garment hat = null;
            for (Garment g : pick(wardrobe, used, Cat.SOMBRERO)) {
                if (hat == null || totals.get(g.id) < totals.get(hat.id)) hat = g;
            }
            if (hat != null) d.items.add(hat.id);
        }
        if (choice[0].cat == Cat.CAMISA) d.note = "Camisa por dentro.";
    }

    /**
     * Reglas de un conjunto de diario.
     * <ul>
     *   <li>El jersey contrasta con lo que lleva debajo, y la chaqueta con lo que cubre (no el impermeable).</li>
     *   <li>La americana va sola sobre una camisa o una camiseta oscura, nunca sobre jersey.</li>
     *   <li>El estilo de las prendas no se separa más de un nivel (nada de americana con deportivas).</li>
     * </ul>
     */
    static boolean valid(Garment[] o) {
        Garment top = o[0], jersey = o[1], outer = o[2];
        Garment under = jersey != null ? jersey : top;
        if (jersey != null && !Colors.contrasts(top.color, jersey.color)) return false;
        // Sobre camiseta, la americana no necesita contrastar: negro o gris oscuro bajo marino es un clásico.
        // El impermeable tampoco: se lleva cerrado y encima de todo.
        boolean free = outer != null && (outer.cat == Cat.AMERICANA || outer.cat == Cat.IMPERMEABLE);
        if (outer != null && !free && !Colors.contrasts(under.color, outer.color)) return false;
        if (outer != null && outer.cat == Cat.AMERICANA) {
            if (jersey != null) return false;
            if (top.cat != Cat.CAMISA && Colors.lightness(top.color) >= 45) return false;
            // Sobre camisa sí debe contrastar: camisa azul oscuro con americana marino queda todo en azul.
            if (top.cat == Cat.CAMISA && !Colors.contrasts(top.color, outer.color)) return false;
        }
        int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
        for (Garment g : o) {
            if (g == null) continue;
            min = Math.min(min, g.level);
            max = Math.max(max, g.level);
        }
        return max - min <= 1;
    }

    /** Primera prenda activa para el trabajo (de uso formal o ambos) de ese tipo con usos limpios. */
    private static Garment first(Collection<Garment> all, Map<String, Integer> used, Cat cat) {
        Garment best = null;
        for (Garment g : all) {
            if (!g.active || g.use == Model.Use.INFORMAL || g.cat != cat || g.remaining(used.get(g.id)) <= 0) continue;
            if (best == null || g.totalWears < best.totalWears) best = g;
        }
        return best;
    }

    /**
     * Con lluvia, solo el calzado de lluvia si hay alguno; sin lluvia, nunca el calzado de lluvia,
     * salvo que no quede otro (entonces vale cualquiera antes que dejar el día sin calzado).
     */
    private static List<Garment> rainShoes(List<Garment> shoes, boolean raining) {
        List<Garment> out = new ArrayList<>();
        for (Garment g : shoes) if (g.rain == raining) out.add(g);
        return out.isEmpty() ? shoes : out;
    }

    /** Deja solo las prendas de {@code keep}; si ninguna sigue disponible, devuelve la lista entera. */
    private static List<Garment> keepOnly(List<Garment> list, List<String> keep) {
        List<Garment> out = new ArrayList<>();
        for (Garment g : list) if (keep.contains(g.id)) out.add(g);
        return out.isEmpty() ? list : out;
    }

    /**
     * Comprueba que el día {@code index} puede llevar {@code items} sin pasar del límite de lavado de
     * ninguna prenda, contando el resto de días del plan y las coladas entre medias.
     */
    public static boolean fits(List<Garment> wardrobe, List<PlanDay> days, int index, List<String> items, Settings s) {
        Map<String, Garment> byId = index(wardrobe);
        Garment[] o = new Garment[7];
        for (String id : items) {
            Garment g = byId.get(id);
            if (g == null || !g.forCasual()) return false;
            int slot = slot(g.cat);
            if (slot < 0 || o[slot] != null) return false;
            o[slot] = g;
        }
        if (o[0] == null || o[3] == null || o[4] == null || !valid(Arrays.copyOf(o, 6))) return false;
        // El calzado de la variante debe ser el que elegiría hoy el planificador para ese clima.
        boolean raining = days.get(index).climate == Climate.LLUVIA;
        List<Garment> shoes = new ArrayList<>();
        for (Garment g : wardrobe) if (g.forCasual() && g.cat == Cat.CALZADO) shoes.add(g);
        if (!rainShoes(shoes, raining).contains(o[4])) return false;

        // Solo cuenta el exceso de las prendas de la variante en el periodo de colada de ese día:
        // otro día puede ir por encima del límite con aviso sin que eso impida recuperar la variante.
        Map<String, Integer> used = new HashMap<>();
        for (Garment g : wardrobe) used.put(g.id, g.usedSinceWash);
        boolean inPeriod = false;
        for (int i = 0; i < days.size(); i++) {
            PlanDay d = days.get(i);
            if (i == index) inPeriod = true;
            List<String> list = i == index ? items : d.items;
            if (!d.worn || i == index) for (String id : list) if (used.containsKey(id)) used.put(id, used.get(id) + 1);
            boolean washed = d.weekday() == s.laundryDay;
            if (inPeriod && (washed || i == days.size() - 1)) {
                for (String id : items) {
                    Garment g = byId.get(id);
                    if (g.washEvery > 0 && used.get(id) > g.qty * g.washEvery) return false;
                }
                return true;
            }
            if (washed) for (String id : used.keySet()) used.put(id, 0);
        }
        return true;
    }

    /** Posición de cada tipo en un conjunto de diario: arriba, jersey, capa, pantalón, calzado, cinturón, gorro. */
    private static int slot(Cat cat) {
        switch (cat) {
            case CAMISETA: case CAMISA: return 0;
            case JERSEY: return 1;
            case CHAQUETA: case AMERICANA: case IMPERMEABLE: case ABRIGO: return 2;
            case PANTALON: return 3;
            case CALZADO: return 4;
            case CINTURON: return 5;
            case SOMBRERO: return 6;
            default: return -1;
        }
    }

    /** Prendas de diario de esas categorías con usos limpios; con {@code used} nulo, aunque estén sucias. */
    private static List<Garment> pick(List<Garment> wardrobe, Map<String, Integer> used, Cat... cats) {
        List<Cat> want = Arrays.asList(cats);
        List<Garment> out = new ArrayList<>();
        for (Garment g : wardrobe) {
            boolean clean = used == null || g.remaining(used.get(g.id)) > 0;
            if (g.forCasual() && want.contains(g.cat) && clean) out.add(g);
        }
        return out;
    }

    private static void consume(List<String> items, Map<String, Integer> used, Map<String, Integer> totals) {
        for (String id : items) {
            if (!used.containsKey(id)) continue;
            used.put(id, used.get(id) + 1);
            totals.put(id, totals.get(id) + 1);
        }
    }

    /** Apunta en el armario real lo que se puso un día. */
    public static void wear(List<Garment> wardrobe, PlanDay d) {
        Map<String, Garment> byId = index(wardrobe);
        for (String id : d.items) {
            Garment g = byId.get(id);
            if (g == null) continue;
            g.usedSinceWash++;
            g.totalWears++;
        }
    }

    /** Deshace una confirmación. */
    public static void unwear(List<Garment> wardrobe, PlanDay d) {
        Map<String, Garment> byId = index(wardrobe);
        for (String id : d.items) {
            Garment g = byId.get(id);
            if (g == null) continue;
            g.usedSinceWash = Math.max(0, g.usedSinceWash - 1);
            g.totalWears = Math.max(0, g.totalWears - 1);
        }
    }

    public static void laundry(List<Garment> wardrobe) {
        for (Garment g : wardrobe) g.usedSinceWash = 0;
    }

    /**
     * Identifica un conjunto sin contar calzado, cinturón, tirantes ni sombrero, que cambian poco el aspecto.
     */
    public static String signature(Collection<String> items, Map<String, Garment> byId) {
        List<String> parts = new ArrayList<>();
        for (String id : items) {
            Garment g = byId.get(id);
            if (g != null && (g.cat == Cat.CALZADO || g.cat == Cat.TIRANTES || g.cat == Cat.CINTURON
                    || g.cat == Cat.SOMBRERO)) continue;
            parts.add(id);
        }
        parts.sort(null);
        return join("|", parts);
    }

    private static List<String> ids(Garment[] o) {
        List<String> out = new ArrayList<>();
        for (Garment g : o) if (g != null) out.add(g.id);
        return out;
    }

    static Map<String, Garment> index(List<Garment> wardrobe) {
        Map<String, Garment> m = new HashMap<>();
        for (Garment g : wardrobe) m.put(g.id, g);
        return m;
    }

    /** {@code String.join} solo existe desde Android 8 y la app admite Android 7. */
    private static String join(String sep, List<String> parts) {
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (sb.length() > 0) sb.append(sep);
            sb.append(p);
        }
        return sb.toString();
    }

    private static String[] concat(String[] a, String[] b) {
        String[] out = Arrays.copyOf(a, a.length + b.length);
        System.arraycopy(b, 0, out, a.length, b.length);
        return out;
    }
}
