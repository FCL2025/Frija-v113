package client.messages;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * 判斷沒打完整或打錯幾個字的指令是哪一個。
 *
 * <p>只有一個合理答案時才算數，其餘一律列出來讓使用者自己選。這裡只處理字串，
 * 權限與指令類型由 {@link CommandProcessor} 先過濾好再傳進來。
 */
final class CommandMatcher {

    /**
     * 後果影響他人、整個伺服器或無法復原的指令（不含字首）。這些必須打對才會
     * 執行，打錯時只提示正確名稱。
     */
    static final Set<String> EXACT_ONLY = Set.of(
            "ban", "hellban", "tempban", "dcall", "stripeveryone",
            "shutdown_01", "shutdown_02", "shutdowntime", "sql",
            "clearinv", "清除道具", "mesoeveryone", "全服發點數");

    private static final int MAX_SUGGESTIONS = 10;

    /**
     * @param command 可以直接執行的指令，無法確定時為 null
     * @param suggestions {@code command} 為 null 時要提示的指令，可能是空的
     */
    record Match(String command, List<String> suggestions) {
    }

    private CommandMatcher() {
    }

    /**
     * @param typed 使用者輸入的指令，小寫並包含字首
     * @param available 使用者可以用的指令，同樣包含字首
     */
    static Match find(String typed, Collection<String> available) {
        final char prefix = typed.charAt(0);
        final String word = typed.substring(1);
        if (word.isEmpty()) {
            return new Match(null, List.of());
        }
        // 排序後，同一個開頭的指令裡最短的會在最前面
        final TreeSet<String> names = new TreeSet<>();
        for (final String command : available) {
            if (command.charAt(0) == prefix) {
                names.add(command.substring(1));
            }
        }

        final List<String> completions = new ArrayList<>();
        for (final String name : names) {
            if (name.startsWith(word)) {
                completions.add(name);
            }
        }
        String found = word.length() < 2 ? null : commonStart(completions);
        if (found == null) {
            found = closest(word, names);
        }
        if (found != null && !EXACT_ONLY.contains(found)) {
            return new Match(prefix + found, List.of());
        }

        final List<String> suggestions = found != null ? List.of(found)
                : !completions.isEmpty() ? completions : similarStart(word, names);
        return new Match(null, suggestions.stream().limit(MAX_SUGGESTIONS).map(name -> prefix + name).toList());
    }

    /** 唯一的候選，或本身就是其他所有候選開頭的那一個（maxskillsbyjob 與 maxskillsbyjob2）。 */
    private static String commonStart(List<String> completions) {
        if (completions.isEmpty()) {
            return null;
        }
        final String shortest = completions.get(0);
        return completions.stream().allMatch(name -> name.startsWith(shortest)) ? shortest : null;
    }

    /** 錯字在容許範圍內且最接近的指令，有兩個一樣接近時為 null。 */
    private static String closest(String word, Collection<String> names) {
        int best = allowedTypos(word) + 1;
        String found = null;
        for (final String name : names) {
            final int distance = distance(word, name, false);
            if (distance < best) {
                best = distance;
                found = name;
            } else if (distance == best) {
                found = null;
            }
        }
        return found;
    }

    /** 沒打完整又有錯字：開頭最接近的那些指令。 */
    private static List<String> similarStart(String word, Collection<String> names) {
        int best = allowedTypos(word);
        final List<String> found = new ArrayList<>();
        if (best == 0) {
            return found;
        }
        for (final String name : names) {
            final int distance = distance(word, name, true);
            if (distance < best) {
                best = distance;
                found.clear();
            }
            if (distance == best) {
                found.add(name);
            }
        }
        return found;
    }

    private static int allowedTypos(String word) {
        return word.length() < 3 ? 0 : word.length() < 10 ? 1 : 2;
    }

    /**
     * 多打、少打、打錯一個字，或相鄰兩個字對調，各算一個錯字。
     *
     * @param startOnly 只比對 {@code name} 的開頭，後面還沒打的部分不算錯
     */
    private static int distance(String word, String name, boolean startOnly) {
        final int[][] d = new int[word.length() + 1][name.length() + 1];
        for (int j = 0; j <= name.length(); j++) {
            d[0][j] = j;
        }
        for (int i = 1; i <= word.length(); i++) {
            d[i][0] = i;
            for (int j = 1; j <= name.length(); j++) {
                final int change = word.charAt(i - 1) == name.charAt(j - 1) ? 0 : 1;
                d[i][j] = Math.min(Math.min(d[i - 1][j], d[i][j - 1]) + 1, d[i - 1][j - 1] + change);
                if (i > 1 && j > 1 && word.charAt(i - 1) == name.charAt(j - 2) && word.charAt(i - 2) == name.charAt(j - 1)) {
                    d[i][j] = Math.min(d[i][j], d[i - 2][j - 2] + 1);
                }
            }
        }
        int result = d[word.length()][name.length()];
        if (startOnly) {
            for (final int partial : d[word.length()]) {
                result = Math.min(result, partial);
            }
        }
        return result;
    }
}
