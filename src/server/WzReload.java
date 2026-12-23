package server;

import client.SkillFactory;
import client.inventory.PetDataFactory;
import handling.channel.ChannelServer;
import handling.login.LoginInformationProvider;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import provider.MapleDataProviderFactory;
import server.life.MapleLifeFactory;
import server.life.MobAttackInfoFactory;
import server.life.MobSkillFactory;
import server.maps.MapleMapFactory;
import server.maps.MapleReactorFactory;
import server.panel.Names;
import server.quest.MapleQuest;

/**
 * Reads changed WZ data again while the server runs, for {@link WzWatcher} and
 * {@code !reloadwz}.
 *
 * <p>{@link #STEPS} is the only list of what is kept from which WZ file. A new
 * cache of WZ data has to be added to it. Every step reads the new data
 * completely before it replaces the old, so a damaged file changes nothing.
 */
public final class WzReload {

    private static final System.Logger LOG = System.getLogger(WzReload.class.getName());

    private record Step(String label, Set<String> sources, Runnable action) {
    }

    private static final List<Step> STEPS = List.of(
            new Step("道具", Set.of("Character", "Item", "String", "Etc"), () -> MapleItemInformationProvider.getInstance().reload()),
            new Step("寵物", Set.of("Item"), () -> PetDataFactory.clear()),
            new Step("技能", Set.of("Skill", "String"), () -> SkillFactory.reload()),
            new Step("怪物技能", Set.of("Skill"), () -> MobSkillFactory.reload()),
            new Step("怪物擂台", Set.of("Skill"), () -> MapleCarnivalFactory.reload()),
            new Step("怪物與 NPC", Set.of("Mob", "String", "Etc"), () -> MapleLifeFactory.reload()),
            new Step("怪物攻擊", Set.of("Mob"), () -> MobAttackInfoFactory.clear()),
            new Step("任務", Set.of("Quest"), () -> MapleQuest.clearQuests()),
            new Step("購物商城", Set.of("Character", "Item", "Etc"), () -> CashItemFactory.reload()),
            new Step("轉蛋機", Set.of("Character", "Item"), () -> Gachapon.initialize()),
            new Step("強化合成", Set.of("Character", "Item", "Etc"), () -> MakerRecipes.reload()),
            new Step("禁用名稱", Set.of("Etc"), () -> LoginInformationProvider.reload()),
            new Step("反應物", Set.of("Reactor"), () -> MapleReactorFactory.clear()),
            new Step("地圖", Set.of("Map", "String"), () -> MapleMapFactory.reload()),
            new Step("名稱搜尋", Set.of("String"), () -> Names.clear()));

    private WzReload() {
    }

    /** The WZ files the server keeps data from, without the extension. */
    public static Set<String> sources() {
        final Set<String> all = new TreeSet<>();
        STEPS.forEach(step -> all.addAll(step.sources()));
        return all;
    }

    /**
     * @param names such as "Character", which includes Character2.wz
     * @return what happened, one line per message
     */
    public static synchronized List<String> reload(final Collection<String> names) {
        final Set<String> wanted = sources();
        wanted.retainAll(names);
        final List<String> messages = new ArrayList<>();
        if (wanted.isEmpty()) {
            return messages;
        }
        final long start = System.nanoTime();
        for (final String name : List.copyOf(wanted)) {
            try {
                MapleDataProviderFactory.refresh(name);
            } catch (final RuntimeException e) {
                wanted.remove(name);
                messages.add(name + ".wz 讀取失敗，沿用原本的資料：" + e.getMessage());
            }
        }
        final List<String> done = new ArrayList<>();
        for (final Step step : STEPS) {
            if (step.sources().stream().noneMatch(wanted::contains)) {
                continue;
            }
            try {
                step.action().run();
                done.add(step.label());
            } catch (final RuntimeException e) {
                messages.add(step.label() + "讀取失敗，沿用原本的資料：" + e.getMessage());
            }
        }
        final boolean failed = !messages.isEmpty();
        if (!done.isEmpty()) {
            messages.add(0, "已重新讀取 " + String.join("、", wanted) + "（" + String.join("、", done) + "），"
                    + (System.nanoTime() - start) / 1_000_000L + " ms");
        }
        if (wanted.contains("Map") || wanted.contains("Reactor")) {
            final int maps = ChannelServer.getAllInstances().stream().mapToInt(cs -> cs.getMapFactory().getLoadedMaps()).sum();
            if (maps > 0) {
                messages.add("已經載入的 " + maps + " 張地圖維持原狀，要更新請用 !reloadmap <地圖代碼> 或重新啟動");
            }
        }
        LOG.log(failed ? System.Logger.Level.WARNING : System.Logger.Level.INFO,
                "[WZ] " + String.join(System.lineSeparator() + "     ", messages));
        return messages;
    }
}
