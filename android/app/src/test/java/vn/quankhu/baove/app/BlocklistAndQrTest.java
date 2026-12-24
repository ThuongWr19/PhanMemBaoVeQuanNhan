package vn.quankhu.baove.app;

import org.junit.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import vn.quankhu.baove.app.rule.BlocklistFilter;
import vn.quankhu.baove.app.util.BlockCategories;
import vn.quankhu.baove.app.util.QrPayload;

public class BlocklistAndQrTest {

    @Test
    public void findMatch_returnsListedParentDomain() {
        Map<String, String> list = new HashMap<>();
        list.put("w88.com", "GAMBLING");
        assertEquals("w88.com", BlocklistFilter.findMatch("w88.com", list));
        assertEquals("w88.com", BlocklistFilter.findMatch("WWW.m.W88.com", list));
        assertNull(BlocklistFilter.findMatch("notw88.com", list));
        assertNull(BlocklistFilter.findMatch("w88.com.vn", list));
    }

    @Test
    public void category_unknownIsNotSentToServer() {
        assertEquals("Cờ bạc", BlockCategories.label("GAMBLING"));
        assertEquals("GAMBLING", BlockCategories.codeOrNull("GAMBLING"));
        assertNull(BlockCategories.codeOrNull("KHAC"));
        assertNull(BlockCategories.codeOrNull(null));
    }

    @Test
    public void qr_roundTripAndOldFormat() {
        String code = "0b9f0f2e-5c0f-4a59-9f39-0d5f0a1b2c3d";
        QrPayload p = QrPayload.parse(QrPayload.encode(code, "abc_-123"));
        assertEquals(code, p.machineCode);
        assertEquals("abc_-123", p.signature);

        QrPayload old = QrPayload.parse(code);
        assertEquals(code, old.machineCode);
        assertNull(old.signature);

        assertNull(QrPayload.parse("https://example.com/abc"));
        assertNull(QrPayload.parse(""));
    }
}
