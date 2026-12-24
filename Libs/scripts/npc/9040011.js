/* 
 * @Author Lerk
 * 
 * Bulletin Board, Victoria Road: Excavation Site<Camp> (101030104) AND Sharenian: Excavation Site (990000000)
 * 
 * Start of Guild Quest
 */


function action(mode, type, selection) {
    cm.sendOk("<公告> \r\n你的公會充滿勇氣與信任嗎？那就來挑戰公會守護戰吧！\r\n\r\n#b參加條件：#k\r\n1. 必須有 6 名以上的公會成員參加。\r\n2. 必須由公會長或副會長啟動公會守護戰。\r\n3. 參加的公會成員少於 6 人，或是隊長決定提前結束時，公會守護戰就會結束。");
    cm.safeDispose();
}