import com.minilink.util.Base62Util;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class Base62UtilTest {
    @Test
    void encodeAndDecodeRoundTrip() {
        assertEquals("0", Base62Util.encode(0));
        assertEquals("1", Base62Util.encode(1));
        assertEquals("Z", Base62Util.encode(61));
        assertEquals("10", Base62Util.encode(62));

        long sampleId = 123_456_789L;
        assertEquals(sampleId, Base62Util.decode(Base62Util.encode(sampleId)));
    }

    @Test
    void invalidInputsThrow() {
        assertThrows(IllegalArgumentException.class, () -> Base62Util.encode(-1));
        assertThrows(IllegalArgumentException.class, () -> Base62Util.decode("abc$"));
    }
}