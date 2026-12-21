package client.messages.commands;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * GM 指令的說明，顯示在管理面板的「GM 指令」頁。每個 {@code !} 指令都要有。
 *
 * <p>同一個指令寫在多個檔案裡時，只有實際生效的那一個需要。
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface CommandInfo {

    /** 用途，寫給使用指令的人看。 */
    String value();

    CommandCategory category();

    /** 指令後面的參數，{@code <必填>}、{@code [選填]}；沒有參數時不填。 */
    String args() default "";
}
