package server;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.function.ObjIntConsumer;
import java.util.function.ToIntFunction;

/**
 * 暫時改掉一組物件的某個數值，之後再還原。
 *
 * <p>進行中再改一次時，還原的仍是最早的值。期間被別人改過的（面板、{@code Settings.ini}、
 * {@code !exprate}）不還原，以後來的設定為準。
 */
final class TimedOverride<T> {

    private record Saved(int original, int temporary) {
    }

    private final ToIntFunction<T> getter;
    private final ObjIntConsumer<T> setter;
    private final Map<T, Saved> saved = new HashMap<>();
    private int round;

    TimedOverride(final ToIntFunction<T> getter, final ObjIntConsumer<T> setter) {
        this.getter = getter;
        this.setter = setter;
    }

    /**
     * @return 這一輪的編號，交給 {@link #end}
     */
    synchronized int begin(final Collection<T> targets, final int value) {
        for (final T target : targets) {
            final int current = getter.applyAsInt(target);
            final Saved before = saved.get(target);
            final int original = before != null && before.temporary() == current ? before.original() : current;
            saved.put(target, new Saved(original, value));
            setter.accept(target, value);
        }
        return ++round;
    }

    /**
     * @return 已經有更新的一輪、這次不必還原時為 false
     */
    synchronized boolean end(final int endingRound) {
        if (endingRound != round) {
            return false;
        }
        saved.forEach((target, s) -> {
            if (getter.applyAsInt(target) == s.temporary()) {
                setter.accept(target, s.original());
            }
        });
        saved.clear();
        return true;
    }
}
