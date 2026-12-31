package client;

import static client.MapleCharacter.GiftResult.INSUFFICIENT_POINTS;
import static client.MapleCharacter.GiftResult.SENT;
import static client.MapleCharacter.GiftResult.STORAGE_FAILURE;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import server.CashShop;

class CashGiftPaymentTest {

    private final MapleCharacter sender = new MapleCharacter(false);

    private static Connection connection(int affectedRows) {
        PreparedStatement statement = (PreparedStatement) Proxy.newProxyInstance(
                PreparedStatement.class.getClassLoader(), new Class<?>[]{PreparedStatement.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("executeUpdate")) {
                        if (affectedRows < 0) {
                            throw new SQLException("Test insert failure");
                        }
                        return affectedRows;
                    }
                    return null;
                });
        return (Connection) Proxy.newProxyInstance(Connection.class.getClassLoader(), new Class<?>[]{Connection.class},
                (proxy, method, args) -> statement);
    }

    private MapleCharacter.GiftResult send(int rows) {
        return sender.chargeForGift(100, () -> CashShop.gift(connection(rows), 1, "寄件人", "你好", 10100000, 7));
    }

    @Test
    void chargeOnlyAfterOneGiftWasInserted() {
        sender.setCSPoints(1, 100);
        assertEquals(STORAGE_FAILURE, send(-1));
        assertEquals(STORAGE_FAILURE, send(0));
        assertEquals(100, sender.getCSPoints(1));
        assertEquals(SENT, send(1));
        assertEquals(0, sender.getCSPoints(1));
        assertEquals(INSUFFICIENT_POINTS, sender.chargeForGift(100, () -> {
            throw new AssertionError("Insufficient points must prevent the gift insert");
        }));
    }

    @Test
    void concurrentGiftsCanSpendTheBalanceOnlyOnce() throws Exception {
        sender.setCSPoints(1, 100);
        AtomicInteger writes = new AtomicInteger();
        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> sender.chargeForGift(100, () -> writes.incrementAndGet() == 1));
            var second = executor.submit(() -> sender.chargeForGift(100, () -> writes.incrementAndGet() == 1));
            assertEquals(first.get() == SENT ? INSUFFICIENT_POINTS : SENT, second.get());
            assertEquals(1, writes.get());
        }
        assertEquals(0, sender.getCSPoints(1));
    }
}
