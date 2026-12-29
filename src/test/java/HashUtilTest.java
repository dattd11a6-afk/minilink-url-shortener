import com.minilink.util.HashUtil;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HashUtilTest {

    @Test
    void hashIp_returns64CharSha256Hex() {
        String hash = HashUtil.hashIp("127.0.0.1");
        assertNotNull(hash);
        assertEquals(64, hash.length());
        assertTrue(hash.matches("^[0-9a-f]{64}$"));
    }

    @Test
    void hashIp_isDeterministicAndTrimsSpaces() {
        String h1 = HashUtil.hashIp("127.0.0.1");
        String h2 = HashUtil.hashIp("  127.0.0.1  ");
        assertEquals(h1, h2);
    }

    @Test
    void hashIp_differentIpsProduceDifferentHashes() {
        assertNotEquals(HashUtil.hashIp("127.0.0.1"), HashUtil.hashIp("192.168.1.1"));
    }

    @Test
    void hashIp_nullOrBlankReturnsNull() {
        assertNull(HashUtil.hashIp(null));
        assertNull(HashUtil.hashIp("   "));
    }
}