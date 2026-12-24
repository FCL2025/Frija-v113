/*
 * 任務 2151「謠言的真相-武術教練」：問完就完成，任務 2144 需要它。對話來自 Say.img。
 * completeQuest 會照 Act 給經驗值。
 */
var status = -1;
var lines = [
    "找我有什麼事嗎？\r\n#b#L0#你聽說過妖怪樹木？#l",
    "妖怪樹木嘛... 看來你是指#b#o3220000##k吧！\r\n#b#L0##o3220000#是什麼啊？#l",
    "#m102000000#是一種從遠古時期就存在的樹種， 但是歷經長久的歲月，這棵妖怪樹木也變得暴躁憤怒...特別是當它看到人類破壞森林，而使森林逐漸乾枯萎縮，就變得更加憤怒。\r\n#b#L0#然後怎麼樣了呢？#l",
    "最後...樹木的憤怒讓它化身為怪物，現在它瘋狂地掠奪大地的養分。你別想知道太多，我能理解你的好奇心，但它是所有木妖之王，可不是可以輕視的對象。"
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
        qm.completeQuest(2151);
        qm.sendOk(lines[lines.length - 1]);
        qm.dispose();
    }
}

function end(mode, type, selection) {
    qm.dispose();
}
