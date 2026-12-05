package vn.quankhu.baove.app.vpn;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

public class DnsPacket {

    public static class Query {
        public byte[] raw;
        public int length;
        public int txId;
        public int flags;
        public String domain;
        public int questionEndOffset;
    }

    public static Query parse(byte[] data, int length) {
        if (length < 12) return null;
        Query q = new Query();
        q.raw = data;
        q.length = length;
        q.txId  = ((data[0] & 0xFF) << 8) | (data[1] & 0xFF);
        q.flags = ((data[2] & 0xFF) << 8) | (data[3] & 0xFF);

        // QR bit = 0 nghĩa là query
        if ((q.flags & 0x8000) != 0) return null;

        int qdcount = ((data[4] & 0xFF) << 8) | (data[5] & 0xFF);
        if (qdcount < 1) return null;

        StringBuilder sb = new StringBuilder();
        int offset = 12;
        while (offset < length) {
            int len = data[offset] & 0xFF;
            if (len == 0) { offset++; break; }
            if (len > 63) return null; // compression pointer không hợp lệ trong question
            if (offset + 1 + len > length) return null;
            if (sb.length() > 0) sb.append('.');
            sb.append(new String(data, offset + 1, len, StandardCharsets.UTF_8));
            offset += 1 + len;
        }
        // QTYPE (2) + QCLASS (2) = 4 byte
        if (offset + 4 > length) return null;
        q.questionEndOffset = offset + 4;
        q.domain = sb.toString().toLowerCase(Locale.ROOT);
        return q;
    }

    public static byte[] nxdomain(Query q) {
        byte[] resp = new byte[q.questionEndOffset];
        System.arraycopy(q.raw, 0, resp, 0, q.questionEndOffset);

        // QR=1, RD=copy, RA=1, RCODE=3 (NXDOMAIN)
        int newFlags = 0x8000 | (q.flags & 0x0100) | 0x0080 | 0x0003;
        resp[2] = (byte) ((newFlags >> 8) & 0xFF);
        resp[3] = (byte) (newFlags & 0xFF);

        // ANCOUNT=0, NSCOUNT=0, ARCOUNT=0
        resp[6] = 0; resp[7] = 0;
        resp[8] = 0; resp[9] = 0;
        resp[10] = 0; resp[11] = 0;

        return resp;
    }
}