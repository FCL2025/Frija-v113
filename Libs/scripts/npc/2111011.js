/*
 * 失蹤煉金術士的家 (261000001) 的牆壁，任務 3311「線索」：
 * 找到墜飾的線索後，任務記錄變成 5 (Check.img 的 infoex) 就能回報。
 */
function start() {
    if (cm.isQuestActive(3311)) {
        cm.sendNext("#b(牆壁上寫了一些字…仔細一看，是關於某個墜飾的內容。去告訴#p2111000#吧。)#k");
        cm.forceStartQuest(3311, "5");
    } else {
        cm.sendOk("#b(只是一面老舊的牆壁。)#k");
    }
    cm.dispose();
}
