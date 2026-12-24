/*
 * 過去的記憶裡的特力 (926120200)。這張地圖沒有出口，由這裡回到派溫的研究室。
 */
function start() {
    cm.sendYesNo("#b(#p2111002#專心地進行研究，沒有注意到這裡。要回到#m261020401#嗎？)#k");
}

function action(mode, type, selection) {
    if (mode == 1) {
        cm.warp(261020401, 0);
    }
    cm.dispose();
}
