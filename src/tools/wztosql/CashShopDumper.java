/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package tools.wztosql;

import database.DatabaseConnection;
import client.inventory.MapleInventoryType;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import provider.MapleData;
import provider.MapleDataProvider;
import provider.MapleDataProviderFactory;
import provider.MapleDataTool;
import server.CashItemFactory;
import server.CashItemInfo.CashModInfo;
import server.MapleItemInformationProvider;
import tools.Encodings;

/**
 * Puts every cash item of Commodity.img on sale by inserting a row for it into
 * cashshop_modified_items, about 3600 more than sql/twmsv113.sql has.
 *
 * <p>With a current Hook.dll the client shows all of them. An older one needs a
 * row per item in the CS_OPEN packet, and {@code MTSCSPacket.warpCS} leaves out
 * what does not fit into its 65531 bytes.
 *
 * @author Flower
 */
public class CashShopDumper {

    private static final MapleDataProvider data = MapleDataProviderFactory.getDataProvider(new File(System.getProperty("net.sf.odinms.wzpath") + "/Etc.wz"));

    public static void main(String[] args) {
        CashItemFactory.getInstance().initialize();
        Collection<CashModInfo> list = CashItemFactory.getInstance().getAllModInfo();

        final List<Integer> itemids = new ArrayList<>();

        Map<Integer, List<String>> dics = new HashMap<>();

        try (Connection con = DatabaseConnection.getConnection()) {
            for (MapleData field : data.getData("Commodity.img").getChildren()) {
                try {
                    final int itemId = MapleDataTool.getIntConvert("ItemId", field, 0);
                    final int sn = MapleDataTool.getIntConvert("SN", field, 0);
                    final int count = MapleDataTool.getIntConvert("Count", field, 0);
                    final int price = MapleDataTool.getIntConvert("Price", field, 0);
                    final int priority = MapleDataTool.getIntConvert("Priority", field, 0);
                    final int period = MapleDataTool.getIntConvert("Period", field, 0);
                    final int gender = MapleDataTool.getIntConvert("Gender", field, -1);
                    final int meso = MapleDataTool.getIntConvert("Meso", field, 0);
                    // A29：這裡以前有一個「同一個 itemId 只留第一個 SN」的去重（qq 清單），被註解掉了，
                    // qq 只剩寫入。去重關著才是對的：cashshop_modified_items 以 serial 為主鍵，
                    // 同一件道具的不同 SN 是不同的商品（期限、數量、價格各異），本來就該各一列。
                    if (itemId == 0) {
                        continue;
                    }

                    int cat = itemId / 10000;
                    if (dics.get(cat) == null) {
                        dics.put(cat, new ArrayList<>());
                    }
                    boolean check = false;
                    if (meso > 0 || !CashModInfo.hasPrice(sn, 0, price)) {
                        check = true;
                    }
                    if (MapleItemInformationProvider.getInstance().getInventoryType(itemId) == MapleInventoryType.EQUIP) {
                        if (!MapleItemInformationProvider.getInstance().isCashItem(itemId)) {
                            check = true;
                        }
                    }
                    if (MapleItemInformationProvider.getInstance().getInventoryType(itemId) == MapleInventoryType.EQUIP) {
                        if (period > 0) {
                            check = true;
                        }
                    }

                    if (check) {
                        System.out.println(MapleItemInformationProvider.getInstance().getName(itemId));
                        continue;
                    }
                    try (PreparedStatement ps = con.prepareStatement("INSERT INTO cashshop_modified_items (serial, showup,itemid,priority,period,gender,count,meso,discount_price,mark, unk_1, unk_2, unk_3, name) VALUES ( ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
                        ps.setInt(1, sn);
                        ps.setInt(2, 1);
                        ps.setInt(3, 0);
                        ps.setInt(4, 0);
                        ps.setInt(5, period);
                        ps.setInt(6, gender);
                        ps.setInt(7, count > 1 ? count : 0);
                        ps.setInt(8, meso);
                        ps.setInt(9, price);

                        ps.setInt(10, 0);
                        ps.setInt(11, 0);
                        ps.setInt(12, 0);
                        ps.setInt(13, 0);
                        ps.setString(14, MapleItemInformationProvider.getInstance().getName(itemId));

                        String sql = ps.toString().split(":")[1].trim() + ";";
                        ps.executeUpdate();
                        dics.get(cat).add("-- " + MapleItemInformationProvider.getInstance().getName(itemId) + "\n" + sql);
                    }

                } catch (SQLException ex) {
                    System.out.println(ex);
                }

            }
        } catch (SQLException ex) {
            System.out.println(ex);
        }

        for (Integer key : dics.keySet()) {

            File fout = new File("cashshopItems/" + key.toString() + ".sql");
            // cashshopItems/ is output, not input, and is not kept in the repo -
            // create it, or createNewFile below throws "the system cannot find
            // the path specified" once per category and nothing gets written.
            final File outDir = fout.getParentFile();
            if (outDir != null && !outDir.isDirectory() && !outDir.mkdirs()) {
                System.out.println("Could not create " + outDir.getPath());
                continue;
            }
            List<String> l = dics.get(key);
            FileOutputStream fos = null;
            try {
                if (!fout.exists()) {
                    fout.createNewFile();
                }
                fos = new FileOutputStream(fout);
                BufferedWriter bw = new BufferedWriter(new OutputStreamWriter(fos, Encodings.NATIVE));
                for (int i = 0; i < l.size(); i++) {
                    bw.write(l.get(i));
                    bw.newLine();
                }

                bw.close();

            } catch (FileNotFoundException ex) {
                System.out.println(ex);
            } catch (IOException ex) {
                System.out.println(ex);
            } finally {
                try {
                    if (fos != null) {
                        fos.close();
                    }
                } catch (IOException ex) {
                    System.out.println(ex);
                }
            }

        }

    }
}
