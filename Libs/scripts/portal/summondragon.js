// 九靈龍的巢穴（240040611）：把九靈龍的蛋放回巢穴。
// 反應器 2406000 的狀態 0 沒有事件，hitReactor 不會有任何作用，要直接設成狀態 1（蛋）。
// 之後玩家打蛋，反應器腳本 2406000 才會召喚任務 3706 的 NPC 2081008。
function enter(pi) {
    if (pi.haveItem(4001094)) {
        var nest = pi.getMap().getReactorByName("dragonBaby");
        var nest2 = pi.getMap().getReactorByName("dragonBaby2");
        // 蛋已經放好或已經孵化時不能再扣一顆
        if (nest != null && nest2 != null && nest.getState() == 0 && !pi.getMap().containsNPC(2081008)) {
            nest.forceHitReactor(1);
            nest2.forceHitReactor(1);
            pi.gainItem(4001094, -1);
            pi.playerMessage(5, "懷裡的九靈龍的蛋發出神秘的光芒，回到了巢穴。請敲開蛋殼。");
        }
    }
}
