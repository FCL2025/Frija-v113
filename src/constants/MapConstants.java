/*
 This file is part of the OdinMS Maple Story Server
 Copyright (C) 2008 ~ 2010 Patrick Huy <patrick.huy@frz.cc> 
 Matthias Butz <matze@odinms.de>
 Jan Christian Meyer <vimes@odinms.de>

 This program is free software: you can redistribute it and/or modify
 it under the terms of the GNU Affero General Public License version 3
 as published by the Free Software Foundation. You may not use, modify
 or distribute this program under any other version of the
 GNU Affero General Public License.

 This program is distributed in the hope that it will be useful,
 but WITHOUT ANY WARRANTY; without even the implied warranty of
 MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 GNU Affero General Public License for more details.

 You should have received a copy of the GNU Affero General Public License
 along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package constants;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import server.maps.FieldLimitType;
import server.maps.MapleMapObjectType;

/**
 * 地圖相關的常數與判斷。
 *
 * <p>從 {@code GameConstants} 拆出來的一部分，加上這個類別原本就有的
 * 活動地圖判斷。收的是拿 mapId 去分類的東西（{@link #isForceRespawn}、
 * {@link #isEventMap}、{@link #blockedMaps}）、視野範圍
 * （{@link #maxViewRangeSq()}），以及地圖物件的廣播型別清單
 * （{@link #rangedMapobjectTypes}）。
 *
 * <p>與物品有關的判斷在 {@code ItemConstants}，與職業有關的在
 * {@code JobConstants}。
 */
public class MapConstants {

    /**
     * 活動地圖（109xxxxxx 那一帶）。唯一的呼叫端是 {@code PlayerHandler}，
     * 用來決定死亡時能不能用原地復活術（5510000）——在活動地圖裡不行，一律回城。
     *
     * <p>A33：{@code GameConstants} 以前有一個同簽章、零呼叫端的 {@code isEventMap}，
     * 多算了 {@code 809040000..809040100}，註解說那是婚禮地圖。查證後兩件事都不成立：
     * {@code String.wz} 裡那兩個 id 的名字是「サバイバルイベント」（求生活動），
     * 而且 v113 的 {@code Map.wz} 根本沒有這兩張地圖。所以兩個版本在這台伺服器上
     * 沒有任何可觀察的差別，已刪掉那一個。
     */
    public static boolean isEventMap(final int mapid) {
        return mapid >= 109010000 && mapid < 109050000 || mapid > 109050001 && mapid < 109090000;
    }

    /**
     * 一般野外地圖：裝備的生怪效果（{@code server.EquipEffects}）只在這裡生效。
     *
     * <p>副本、組隊任務、Boss 房、轉職考驗和活動地圖在 WZ 裡都禁止換頻道
     * （{@code fieldLimit} 的 {@link FieldLimitType#ChannelSwitch}）、有時間限制，
     * 或有自己的 {@code fieldType}。不能用 {@code forcedReturn} 判斷：廢棄礦坑、
     * 試煉洞窟、寺院通道這些練功地圖也有設。{@code town} 也不行，菇菇山就有設。
     *
     * <p>下面的編號是 WZ 沒有標示清楚的：108 轉職考驗、109 活動、180 GM 地圖、
     * 682 萬聖節鬼屋，以及 9 開頭的副本、武陵道場、金字塔和怪物擂台。
     */
    public static boolean isField(final int mapid, final int fieldType, final int timeLimit, final int fieldLimit) {
        final int area = mapid / 1000000;
        return mapid < 900000000 && area != 108 && area != 109 && area != 180 && area != 682
                && fieldType == 0 && timeLimit <= 0 && !FieldLimitType.ChannelSwitch.check(fieldLimit);
    }

    public static final List<MapleMapObjectType> rangedMapobjectTypes = Collections.unmodifiableList(Arrays.asList(
            MapleMapObjectType.ITEM,
            MapleMapObjectType.MONSTER,
            MapleMapObjectType.DOOR,
            MapleMapObjectType.REACTOR,
            MapleMapObjectType.SUMMON,
            MapleMapObjectType.NPC,
            MapleMapObjectType.MIST));

    /**
     * 客戶端能選的最大解析度。解析度清單在 Frija-TMSLauncher 的
     * {@code Hook/Resolution.cpp}，那邊加了更大的就要一起改這裡。
     */
    private static final int MAX_SCREEN_WIDTH = 3840;
    private static final int MAX_SCREEN_HEIGHT = 2160;

    /** 視野半徑的平方，換算半徑 ≈ 4405.8。詳見 {@link #maxViewRangeSq()}。 */
    private static final int MAX_VIEW_RANGE_SQ =
            MAX_SCREEN_WIDTH * MAX_SCREEN_WIDTH + MAX_SCREEN_HEIGHT * MAX_SCREEN_HEIGHT;

    /**
     * 視野半徑的平方：最大解析度的畫面對角線。
     *
     * <p>怪物、NPC、掉落物等物件超出這個距離，客戶端就收不到。用對角線而不是
     * 半個畫面，是因為鏡頭會貼齊地圖邊緣：玩家站在地圖角落時，畫面的另一端離他
     * 正好是一整個畫面。伺服器不知道每個玩家選哪個解析度，所以一律用最大的。
     *
     * <p>2026-12 以前是 800000（半徑 ≈ 894），只夠 800x600。呼叫端全部在
     * {@code server.maps.MapleMap}，都拿它跟 {@code Point.distanceSq} 比；
     * 攻擊、撿物等動作的距離檢查是另外的常數，不受影響。
     */
    public static int maxViewRangeSq() {
        return MAX_VIEW_RANGE_SQ;
    }

    public static int[] blockedMaps = {109050000, 280030000, 240060200, 280090000, 280030001, 240060201, 950101100, 950101010};
    //If you can think of more maps that could be exploitable via npc,block nao pliz!

    public static boolean isForceRespawn(int mapid) {
        switch (mapid) {
            case 925100100: //crocs and stuff
                return true;
            default:
                return mapid / 100000 == 9800 && (mapid % 10 == 1 || mapid % 1000 == 100);
        }
    }

    public static int getCustomSpawnID(int summoner, int def) {
        switch (summoner) {
            case 9400589:
            case 9400748: //MV
                return 9400706; //jr
            default:
                return def;
        }
    }
}
