/*
 * 任務 2150「謠言的真相-義安」：問完就完成，任務 2144 需要它。對話來自 Say.img。
 * completeQuest 會照 Act 給經驗值。
 */
var status = -1;
var lines = [
    "哈囉你好！今天來有什麼事嗎？\r\n#b#L0#你聽說過妖怪樹木嗎？#l",
    "哎呀！你從哪聽到的謠言？聽說不久前 #m100000000#的#p1012108#在前往 #m102000000#的途中，看到了妖怪了呢！\r\n#b#L0#真的嗎？#l",
    "就當他在深夜，從#m100000000#回來的路上，黑暗中傳來踩踏樹枝的聲音，周遭似乎有好幾隻眼睛注視著卡蜜拉，就像是想要把她抓起來吃掉似的...\r\n#b#L0#真的有這種事情？#l",
    "#p1012108#嚇得暈了過去。天亮後人們前去查看狀況，卻沒有發現任何線索。我想肯定是有鬼，這該怎麼辦？搞得大家都嚇得都不敢去村外了呢！"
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
        qm.completeQuest(2150);
        qm.sendOk(lines[lines.length - 1]);
        qm.dispose();
    }
}

function end(mode, type, selection) {
    qm.dispose();
}
