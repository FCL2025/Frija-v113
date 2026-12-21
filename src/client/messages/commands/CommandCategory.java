package client.messages.commands;

/** 管理面板「GM 指令」頁的分類，依宣告的順序顯示。 */
public enum CommandCategory {

    QUERY("查詢"),
    PLAYER("玩家管理"),
    CHARACTER("角色與技能"),
    ITEM("道具與貨幣"),
    MAP("傳送與地圖"),
    MONSTER("怪物"),
    NPC("NPC 與反應爐"),
    CHAT("公告與聊天"),
    EVENT("活動與副本"),
    QUEST("任務"),
    SERVER("倍率與伺服器"),
    DEBUG("除錯");

    private final String label;

    CommandCategory(final String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
