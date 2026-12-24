/*
        This file is part of the OdinMS Maple Story Server
    Copyright (C) 2008 Patrick Huy <patrick.huy@frz.cc>
                       Matthias Butz <matze@odinms.de>
                       Jan Christian Meyer <vimes@odinms.de>

    This program is free software: you can redistribute it and/or modify
    it under the terms of the GNU Affero General Public License as
    published by the Free Software Foundation version 3 as published by
    the Free Software Foundation. You may not use, modify or distribute
    this program under any other version of the GNU Affero General Public
    License.

    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU Affero General Public License for more details.

    You should have received a copy of the GNU Affero General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/
/*
        Author: Biscuit
*/

function start() {
    if (!cm.isQuestActive(20710)) {
        cm.sendOk("垃圾桶裡只有一堆發臭的垃圾。");
    } else if (cm.haveItem(4032136)) {
        cm.sendOk("已經拿到#b#t4032136##k了，趕快拿去交給#b#p1103002##k吧。");
    } else if (!cm.canHold(4032136, 1)) {
        cm.sendOk("其他欄空間不足，請先整理一下背包。");
    } else {
        cm.gainItem(4032136, 1);
        cm.sendOk("在垃圾桶裡找到了#b#t4032136##k。");
    }
    cm.dispose();
}
