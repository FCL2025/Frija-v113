/*
 * 任務 4659「機器小子升級」：寵物的進化由妖精瑪麗 (npc/1032102) 負責，這裡只告訴玩家去那裡，
 * 接下後就直接完成（可以重複接）。
 */
function start(mode, type, selection) {
    end(mode, type, selection);
}

function end(mode, type, selection) {
    qm.sendNext("寵物的進化由#b#m101000200##k的#b#p1032102##k負責。請把 15級以上的#b#t5000048##k召喚出來，帶著#b#t5380000# 1個#k去找#p1032102#吧。");
    qm.forceCompleteQuest();
    qm.dispose();
}
