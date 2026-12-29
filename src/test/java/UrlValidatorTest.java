import com.minilink.util.UrlValidator;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class UrlValidatorTest {

    @Test
    void validateUrl_acceptsHttpAndHttps() {
        assertEquals("https://example.com/path?a=1", UrlValidator.validateUrl("https://example.com/path?a=1"));
        assertEquals("http://example.com", UrlValidator.validateUrl("http://example.com"));
    }

    @Test
    void validateUrl_rejectsDangerousOrInvalidSchemes() {
        assertThrows(IllegalArgumentException.class, () -> UrlValidator.validateUrl("javascript:alert(1)"));
        assertThrows(IllegalArgumentException.class, () -> UrlValidator.validateUrl("file:///etc/passwd"));
        assertThrows(IllegalArgumentException.class, () -> UrlValidator.validateUrl(""));
        assertThrows(IllegalArgumentException.class, () -> UrlValidator.validateUrl("not-a-url"));
    }

    @Test
    void validateAlias_acceptsValidAlias() {
        assertEquals("java-docs_2026", UrlValidator.validateAlias("java-docs_2026"));
        assertNull(UrlValidator.validateAlias("   "));
    }

    @Test
    void validateAlias_rejectsInvalidAlias() {
        assertThrows(IllegalArgumentException.class, () -> UrlValidator.validateAlias("ab"));
        assertThrows(IllegalArgumentException.class, () -> UrlValidator.validateAlias("has space"));
        assertThrows(IllegalArgumentException.class, () -> UrlValidator.validateAlias("bad/slash"));
    }
}