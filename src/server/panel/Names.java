package server.panel;

import client.SkillFactory;
import constants.ItemConstants;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import provider.MapleData;
import provider.MapleDataProvider;
import provider.MapleDataProviderFactory;
import provider.MapleDataTool;
import server.MapleItemInformationProvider;
import tools.Pair;

/**
 * Item, monster and NPC names for the data editors, and a substring search
 * over them; map names for the player list. The {@code !sea} GM command searches
 * items and map names with their street.
 *
 * <p>Items come from {@code MapleItemInformationProvider.getAllItems()},
 * which the game already caches. Monsters and NPCs are read once from
 * {@code String.wz/Mob.img} and {@code Npc.img} - the same files
 * {@code MapleLifeFactory} reads, but that class only exposes them one id at
 * a time and through objects far heavier than a name. Everything here is a
 * few thousand strings, built lazily on the first request and kept.
 */
public final class Names {

    private static volatile Map<Integer, String> items;
    private static volatile Map<Integer, String> mobs;
    private static volatile Map<Integer, String> npcs;
    private static volatile Map<Integer, String> skills;
    private static volatile Map<Integer, String> maps;
    private static volatile Map<Integer, String> mapTitles;

    private Names() {
    }

    /** For {@link server.WzReload}. */
    public static synchronized void clear() {
        items = null;
        mobs = null;
        npcs = null;
        skills = null;
        maps = null;
        mapTitles = null;
    }

    public static Map<Integer, String> items() {
        Map<Integer, String> m = items;
        if (m == null) {
            synchronized (Names.class) {
                m = items;
                if (m == null) {
                    final Map<Integer, String> fresh = new LinkedHashMap<>();
                    for (final Pair<Integer, String> p : MapleItemInformationProvider.getInstance().getAllItems()) {
                        fresh.put(p.getLeft(), p.getRight());
                    }
                    items = m = Collections.unmodifiableMap(fresh);
                }
            }
        }
        return m;
    }

    /** The equipment among {@link #items()}. */
    static Map<Integer, String> equips() {
        final Map<Integer, String> out = new LinkedHashMap<>(items());
        out.keySet().removeIf(id -> !ItemConstants.isEquip(id));
        return out;
    }

    static Map<Integer, String> mobs() {
        Map<Integer, String> m = mobs;
        if (m == null) {
            synchronized (Names.class) {
                m = mobs;
                if (m == null) {
                    mobs = m = readStrings("Mob.img");
                }
            }
        }
        return m;
    }

    static Map<Integer, String> npcs() {
        Map<Integer, String> m = npcs;
        if (m == null) {
            synchronized (Names.class) {
                m = npcs;
                if (m == null) {
                    npcs = m = readStrings("Npc.img");
                }
            }
        }
        return m;
    }

    static Map<Integer, String> skills() {
        Map<Integer, String> m = skills;
        if (m == null) {
            synchronized (Names.class) {
                m = skills;
                if (m == null) {
                    // The file also has the names of the skill books, their codes are the jobs
                    final Map<Integer, String> fresh = new LinkedHashMap<>(readStrings("Skill.img"));
                    fresh.keySet().removeIf(id -> SkillFactory.getSkill(id) == null);
                    skills = m = Collections.unmodifiableMap(fresh);
                }
            }
        }
        return m;
    }

    /** A type of weapon as in {@code item id / 10000 % 100}, null if it isn't one a skill asks for. */
    static String weapon(final int type) {
        return switch (type) {
            case 30 -> "單手劍";
            case 31 -> "單手斧";
            case 32 -> "單手棍";
            case 33 -> "短劍";
            case 34 -> "雙刀";
            case 37 -> "短杖";
            case 38 -> "長杖";
            case 40 -> "雙手劍";
            case 41 -> "雙手斧";
            case 42 -> "雙手棍";
            case 43 -> "槍";
            case 44 -> "矛";
            case 45 -> "弓";
            case 46 -> "弩";
            case 47 -> "拳套";
            case 48 -> "指虎";
            case 49 -> "火槍";
            default -> null;
        };
    }

    static Map<Integer, String> maps() {
        Map<Integer, String> m = maps;
        if (m == null) {
            synchronized (Names.class) {
                m = maps;
                if (m == null) {
                    maps = m = readMapNames(false);
                }
            }
        }
        return m;
    }

    /** Map names with the street in front: "street - map". */
    public static Map<Integer, String> mapTitles() {
        Map<Integer, String> m = mapTitles;
        if (m == null) {
            synchronized (Names.class) {
                m = mapTitles;
                if (m == null) {
                    mapTitles = m = readMapNames(true);
                }
            }
        }
        return m;
    }

    /** {@code Map.img} has one more level than the others: region, then id. */
    private static Map<Integer, String> readMapNames(final boolean withStreet) {
        final Map<Integer, String> out = new LinkedHashMap<>();
        final MapleData root = MapleDataProviderFactory.getDataProvider(
                new File(System.getProperty("net.sf.odinms.wzpath") + "/String.wz")).getData("Map.img");
        if (root != null) {
            for (final MapleData region : root.getChildren()) {
                for (final MapleData child : region.getChildren()) {
                    try {
                        final String name = MapleDataTool.getString("mapName", child, "");
                        final String street = withStreet ? MapleDataTool.getString("streetName", child, "") : "";
                        out.put(Integer.parseInt(child.getName()), street.isEmpty() ? name : street + " - " + name);
                    } catch (final NumberFormatException e) {
                        // Not an id-keyed entry.
                    }
                }
            }
        }
        return Collections.unmodifiableMap(out);
    }

    private static Map<Integer, String> readStrings(final String img) {
        final Map<Integer, String> out = new LinkedHashMap<>();
        final MapleDataProvider wz = MapleDataProviderFactory.getDataProvider(
                new File(System.getProperty("net.sf.odinms.wzpath") + "/String.wz"));
        final MapleData root = wz.getData(img);
        if (root != null) {
            for (final MapleData child : root.getChildren()) {
                try {
                    out.put(Integer.parseInt(child.getName()), MapleDataTool.getString("name", child, ""));
                } catch (final NumberFormatException e) {
                    // Not an id-keyed entry.
                }
            }
        }
        return Collections.unmodifiableMap(out);
    }

    static String item(final int id) {
        final String n = items().get(id);
        return n == null ? MapleItemInformationProvider.getInstance().getName(id) : n;
    }

    static String mob(final int id) {
        return mobs().get(id);
    }

    static String npc(final int id) {
        return npcs().get(id);
    }

    /** The first {@code limit} results of {@link #find}, as JSON rows. */
    static List<Object> search(final Map<Integer, String> names, final String q, final int limit) {
        final List<Object> out = new ArrayList<>();
        for (final Map.Entry<Integer, String> e : find(names, q)) {
            if (out.size() >= limit) {
                break;
            }
            out.add(Json.obj("id", e.getKey(), "name", e.getValue()));
        }
        return out;
    }

    /**
     * Case-insensitive substring match on the name, or on the start of the id
     * when the query is a number, which is how people remember ids. Exact
     * matches come first, then names that start with the query, then the rest.
     */
    public static List<Map.Entry<Integer, String>> find(final Map<Integer, String> names, final String q) {
        final String needle = q.trim().toLowerCase(Locale.ROOT);
        final List<Map.Entry<Integer, String>> exact = new ArrayList<>();
        if (needle.isEmpty()) {
            return exact;
        }
        final boolean byId = needle.matches("[0-9]+");
        final List<Map.Entry<Integer, String>> prefix = new ArrayList<>();
        final List<Map.Entry<Integer, String>> rest = new ArrayList<>();
        for (final Map.Entry<Integer, String> e : names.entrySet()) {
            final String text = byId ? String.valueOf(e.getKey())
                    : e.getValue() == null ? "" : e.getValue().toLowerCase(Locale.ROOT);
            if (text.equals(needle)) {
                exact.add(e);
            } else if (text.startsWith(needle)) {
                prefix.add(e);
            } else if (!byId && text.contains(needle)) {
                rest.add(e);
            }
        }
        exact.addAll(prefix);
        exact.addAll(rest);
        return exact;
    }
}
