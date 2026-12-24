/*
 * 魔法圖書館角落（910110000），WZ 的腳本名稱是 blackShadowEli1。
 * 任務 20718「很可疑的漢斯！」：調查這裡會遇到黑影，記錄 20732 變成 1 就能回去找 1103003 交任務。
 * 客戶端比對的是一般任務記錄 (infoNumber)，要用 forceStartQuest(編號, 值)，不能用 updateInfoQuest。
 */
function start() {
    if (cm.isQuestActive(20718) && cm.getQuestRecord(20732).getCustomData() != "1") {
        cm.forceStartQuest(20732, "1");
        cm.sendOk("#b(角落裡突然竄出一道黑影，攻擊之後就消失了！這裡太危險了，趕快回去告訴#p1103003#吧。)#k");
    } else {
        cm.sendOk("#b(沒有什麼特別的東西。)#k");
    }
    cm.dispose();
}
