/*
 * 特力的秘密書，在失蹤煉金術士的家 (261000001) 的地下書房。任務 3339~3341 由客戶端處理，
 * 沒有任務時可以由這裡回到上面。
 */
function start() {
    cm.sendYesNo("#b(到處都是散亂的書。要離開地下書房嗎？)#k");
}

function action(mode, type, selection) {
    if (mode == 1) {
        cm.warp(261000001, 0);
    }
    cm.dispose();
}
