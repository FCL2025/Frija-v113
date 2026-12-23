package server.panel;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import server.Gachapon.Prize;

class GachaponApiTest {

    private static Prize prize(final Integer chance) {
        return new Prize(2000000, 1, chance, false);
    }

    @Test
    @DisplayName("the chances have to add up")
    void chances() {
        assertNull(GachaponApi.chanceProblem(List.of()));
        assertNull(GachaponApi.chanceProblem(List.of(prize(null))));
        assertNull(GachaponApi.chanceProblem(List.of(prize(999_999), prize(null))));
        assertNull(GachaponApi.chanceProblem(List.of(prize(400_000), prize(600_000))));
        // Too much, nothing left to share, too little without anyone to take the rest
        assertNotNull(GachaponApi.chanceProblem(List.of(prize(400_000), prize(600_001))));
        assertNotNull(GachaponApi.chanceProblem(List.of(prize(1_000_000), prize(null))));
        assertNotNull(GachaponApi.chanceProblem(List.of(prize(999_999))));
    }
}
