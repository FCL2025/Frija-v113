package handling.login.handler;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import client.MapleCharacter;
import client.MapleClient;
import org.apache.mina.core.session.IoSession;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.MockIOSession;
import tools.data.input.ByteArrayByteStream;
import tools.data.input.GenericSeekableLittleEndianAccessor;
import tools.data.input.SeekableLittleEndianAccessor;

/**
 * Tapping Enter through the login makes the client send one more character
 * selection after it has entered the channel. That must not end the connection,
 * while a selection of a character that isn't the account's still must.
 */
class CharSelectTest {

    private final IoSession session = new MockIOSession();
    private final MapleClient client = new MapleClient(null, null, session);

    /** Character id 1; for the second password packet an empty password comes first. */
    private static SeekableLittleEndianAccessor packet(final int... bytes) {
        final byte[] data = new byte[bytes.length];
        for (int i = 0; i < bytes.length; i++) {
            data[i] = (byte) bytes[i];
        }
        return new GenericSeekableLittleEndianAccessor(new ByteArrayByteStream(data));
    }

    @Test
    @DisplayName("a late selection of a player who is in the game is dropped")
    void inGame() {
        client.setPlayer(MapleCharacter.getDefault(client, 1));
        CharLoginHandler.character_WithoutSecondPassword(packet(1, 0, 0, 0), client);
        CharLoginHandler.character_WithSecondPassword(packet(0, 0, 1, 0, 0, 0), client);
        assertFalse(session.isClosing());
        assertFalse(client.login_Auth(1));
    }

    @Test
    @DisplayName("selecting a character of someone else still closes the connection")
    void foreignCharacter() {
        CharLoginHandler.character_WithoutSecondPassword(packet(1, 0, 0, 0), client);
        assertTrue(session.isClosing());
    }

    @Test
    @DisplayName("the same with a second password")
    void foreignCharacterWithSecondPassword() {
        CharLoginHandler.character_WithSecondPassword(packet(0, 0, 1, 0, 0, 0), client);
        assertTrue(session.isClosing());
    }
}
