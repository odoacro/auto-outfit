package app.autooutfit;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Datos de la app. Sin dependencias de Android para poder probar el planificador en la JVM. */
public final class Model {
    private Model() {}

    public enum Cat {
        CAMISETA("Camisetas"), CAMISA("Camisas"), JERSEY("Jerséis"), PANTALON("Pantalones"),
        CHAQUETA("Chaquetas"), AMERICANA("Americanas"), ABRIGO("Abrigos"), IMPERMEABLE("Impermeables"),
        CALZADO("Calzado"), CINTURON("Cinturones"), TIRANTES("Tirantes"), SOMBRERO("Gorros y boinas"),
        CASA("Casa y campo");

        public final String label;
        Cat(String label) { this.label = label; }
    }

    /** Para qué sirve la prenda: diario, trabajo formal o ambos. */
    public enum Use {
        INFORMAL("Diario"), FORMAL("Formal"), AMBOS("Ambos");

        public final String label;
        Use(String label) { this.label = label; }
    }

    public enum Climate {
        FRIO("Frío"), TEMPLADO("Templado"), CALOR("Calor"), LLUVIA("Lluvia");

        public final String label;
        Climate(String label) { this.label = label; }
    }

    public static final class Garment {
        public String id;
        public String name;
        public Cat cat;
        public Use use;
        public int color;
        /** Unidades iguales (por ejemplo, dos camisetas negras de dos packs). */
        public int qty = 1;
        /** Usos de cada unidad antes de lavarla. 0 = no se lava (calzado, chaqueta de uso largo…). */
        public int washEvery;
        /** Usos desde la última colada, sumando todas las unidades. */
        public int usedSinceWash;
        public int totalWears;
        public boolean active = true;
        /** Estilo: 0 deportivo, 1 diario, 2 arreglado, 3 de vestir. Un conjunto no mezcla niveles separados por más de uno. */
        public int level = 1;
        /** Calzado de lluvia: sale todos los días de lluvia y ningún otro. */
        public boolean rain;

        public Garment(String id, String name, Cat cat, Use use, int color, int qty, int washEvery) {
            this.id = id;
            this.name = name;
            this.cat = cat;
            this.use = use;
            this.color = color;
            this.qty = qty;
            this.washEvery = washEvery;
        }

        Garment level(int level) {
            this.level = level;
            return this;
        }

        /** Usos limpios que le quedan hasta la próxima colada. */
        public int remaining(int used) {
            return washEvery == 0 ? Integer.MAX_VALUE : qty * washEvery - used;
        }

        public boolean forCasual() { return active && use != Use.FORMAL; }
    }

    public static final class PlanDay {
        /** Días desde 1970-01-01. */
        public int day;
        public Climate climate = Climate.TEMPLADO;
        public boolean work;
        public final List<String> items = new ArrayList<>();
        public String note = "";
        public String warning = "";
        /** Confirmado con «Me lo he puesto»: ya cuenta en los usos y no se vuelve a planificar. */
        public boolean worn;
        /** Último conjunto de diario de cada clima, para recuperarlo al volver a ese clima. */
        public final Map<String, List<String>> variants = new HashMap<>();
        /**
         * Prendas base (parte de arriba, pantalón, calzado y cinturón) que el planificador debe conservar
         * si puede, cambiando solo las capas. Se vacía al planificar.
         */
        public List<String> keep = new ArrayList<>();

        public PlanDay(int day) { this.day = day; }

        /** 0 = lunes … 6 = domingo (el 1 de enero de 1970 fue jueves). */
        public int weekday() { return weekday(day); }

        public static int weekday(int day) { return Math.floorMod(day + 3, 7); }
    }

    /** Conjunto que se llegó a poner, para no repetirlo en las semanas siguientes. */
    public static final class Worn {
        public final int day;
        public final String signature;
        public final List<String> items;

        public Worn(int day, String signature, List<String> items) {
            this.day = day;
            this.signature = signature;
            this.items = items;
        }
    }

    public static final class Settings {
        /** 0 = lunes … 6 = domingo, -1 = solo a mano. */
        public int laundryDay = 6;
        public int noRepeatWeeks = 4;
        public boolean dark = true;
    }

    /** Armario inicial con la ropa que Recio describió en diciembre de 2026. */
    public static List<Garment> seed() {
        List<Garment> g = new ArrayList<>();
        g.add(new Garment("camiseta-negra", "Camiseta negra", Cat.CAMISETA, Use.INFORMAL, 0x1C1C1E, 2, 1));
        g.add(new Garment("camiseta-gris-oscura", "Camiseta gris oscura", Cat.CAMISETA, Use.INFORMAL, 0x4A4C50, 2, 1));
        g.add(new Garment("camiseta-gris", "Camiseta gris", Cat.CAMISETA, Use.INFORMAL, 0x80838A, 2, 1));
        g.add(new Garment("camiseta-gris-clara", "Camiseta gris muy clara", Cat.CAMISETA, Use.INFORMAL, 0xC8CACE, 2, 1));
        g.add(new Garment("camiseta-salvia", "Camiseta verde salvia", Cat.CAMISETA, Use.INFORMAL, 0x8FA58C, 2, 1));

        // Las camisas Oxford son solo para el trabajo.
        g.add(new Garment("camisa-azul-oscuro", "Camisa Oxford azul oscuro", Cat.CAMISA, Use.FORMAL, 0x2E4A7A, 1, 2).level(3));
        g.add(new Garment("camisa-azul-claro", "Camisa Oxford azul claro", Cat.CAMISA, Use.FORMAL, 0xA9C4E4, 1, 2).level(3));
        g.add(new Garment("camisa-celeste-rayas", "Camisa Oxford celeste de rayas", Cat.CAMISA, Use.FORMAL, 0xC6DDF0, 1, 2).level(3));

        g.add(new Garment("jersey-azul-oscuro", "Jersey azul oscuro", Cat.JERSEY, Use.AMBOS, 0x1F2A44, 1, 3));
        g.add(new Garment("jersey-gris-oscuro", "Jersey gris oscuro", Cat.JERSEY, Use.AMBOS, 0x45474C, 1, 3));

        g.add(new Garment("vaquero-medio", "Vaquero azul medio", Cat.PANTALON, Use.INFORMAL, 0x3F5F8A, 1, 4));
        g.add(new Garment("vaquero-claro", "Vaquero azul claro", Cat.PANTALON, Use.INFORMAL, 0x6F8DB3, 1, 4));
        g.add(new Garment("pantalon-gris", "Pantalón de vestir gris", Cat.PANTALON, Use.FORMAL, 0x7A7D83, 1, 4).level(3));
        g.add(new Garment("pantalon-marino", "Pantalón de vestir azul marino", Cat.PANTALON, Use.FORMAL, 0x1E2B45, 1, 4).level(3));

        g.add(new Garment("chaqueta-campo", "Chaqueta de campo verde oliva", Cat.CHAQUETA, Use.INFORMAL, 0x5B6340, 1, 0));
        g.add(new Garment("americana-marino", "Americana azul marino", Cat.AMERICANA, Use.FORMAL, 0x1E2B45, 1, 0).level(3));
        // Colores supuestos: Recio no los dio y puede cambiarlos en el Armario.
        g.add(new Garment("abrigo-abuelo", "Abrigo del abuelo", Cat.ABRIGO, Use.FORMAL, 0x3A3A3C, 1, 0).level(3));
        g.add(new Garment("chaqueta-ejercito-aire", "Chaqueta del Ejército del Aire", Cat.IMPERMEABLE, Use.AMBOS, 0x4A5A70, 1, 0));

        g.add(new Garment("vans-negras", "Vans negras", Cat.CALZADO, Use.INFORMAL, 0x1C1C1E, 1, 0));
        g.add(new Garment("vans-grises", "Vans grises", Cat.CALZADO, Use.INFORMAL, 0x8A8D93, 1, 0));
        // Color supuesto: Recio no lo dio y puede cambiarlo en el Armario.
        Garment boots = new Garment("botas-trabajo", "Botas de trabajo", Cat.CALZADO, Use.INFORMAL, 0x4A3527, 1, 0);
        boots.rain = true;
        g.add(boots);
        Garment trainers = new Garment("deportivas", "Deportivas viejas", Cat.CALZADO, Use.INFORMAL, 0x5E6066, 1, 0).level(0);
        trainers.active = false;
        g.add(trainers);
        g.add(new Garment("zapatos-negros", "Zapatos de vestir negros", Cat.CALZADO, Use.FORMAL, 0x111111, 1, 0).level(3));
        // El negro va con los zapatos de vestir; el marrón, con vaqueros.
        g.add(new Garment("cinturon-negro", "Cinturón negro", Cat.CINTURON, Use.AMBOS, 0x1C1C1E, 1, 0).level(2));
        g.add(new Garment("cinturon-marron", "Cinturón marrón", Cat.CINTURON, Use.INFORMAL, 0x5C4033, 1, 0));
        // La guía formal usa cinturón: los tirantes quedan fuera hasta que se activen a mano.
        Garment braces = new Garment("tirantes", "Tirantes", Cat.TIRANTES, Use.FORMAL, 0x2A2A2A, 1, 0).level(3);
        braces.active = false;
        g.add(braces);

        g.add(new Garment("boina-verde", "Boina verde oscura", Cat.SOMBRERO, Use.FORMAL, 0x2F4A3A, 1, 0).level(3));
        Garment beanie = new Garment("gorro-lana", "Gorro de lana gris", Cat.SOMBRERO, Use.INFORMAL, 0x80838A, 1, 0);
        beanie.active = false;
        g.add(beanie);

        Garment p1 = new Garment("polar-negro", "Forro polar negro", Cat.CASA, Use.INFORMAL, 0x1C1C1E, 1, 0);
        Garment p2 = new Garment("polar-gris", "Forro polar gris", Cat.CASA, Use.INFORMAL, 0x6E7076, 1, 0);
        p1.active = false;
        p2.active = false;
        g.add(p1);
        g.add(p2);
        return g;
    }
}
