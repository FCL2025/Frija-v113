/*
 * 任務 2152「謠言的真相-蓓蒂」：問完就完成，任務 2144 需要它。對話來自 Say.img。
 * completeQuest 會照 Act 給經驗值。
 */
var status = -1;
var lines = [
    "你好！有什麼事嗎？\r\n#b#L0#你聽說過妖怪樹木嗎？#l",
    "你在幫#p1022006#博士做研究嗎？嗯！我也受博士委託進行了調查，但還沒發現明確的線索。但聽說，最近和#m102000000#交接邊境的魔法森林，其森林面積正在迅速萎縮喔！雖然進行速度還算緩慢，但還是需要留意一下。\r\n#b#L0#好的，謝謝你~#l",
    "抱歉，我不能幫上什麼忙~"
];

function start(mode, type, selection) {
    if (mode != 1) {
        qm.dispose();
        return;
    }
    status++;
    if (status < lines.length - 1) {
        qm.sendSimple(lines[status]);
    } else {
        qm.forceStartQuest();
        qm.completeQuest(2152);
        qm.sendOk(lines[lines.length - 1]);
        qm.dispose();
    }
}

function end(mode, type, selection) {
    qm.dispose();
}
