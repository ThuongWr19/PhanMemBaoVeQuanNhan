package vn.quankhu.baove.app.vpn;

import java.util.Arrays;

/** Parse IP packet + build IP/UDP response. */
public class IpPacket {

    public static class Ipv4 {
        public byte[] raw;
        public int length;
        public int headerLength;
        public int protocol;
        public byte[] srcIp;
        public byte[] dstIp;
        public int payloadOffset;
        public int payloadLength;
    }

    public static Ipv4 parseIpv4(byte[] data, int length) {
        if (length < 20) return null;
        int version = (data[0] >> 4) & 0x0F;
        if (version != 4) return null;
        int ihl = (data[0] & 0x0F) * 4;
        if (length < ihl || ihl < 20) return null;

        Ipv4 ip = new Ipv4();
        ip.raw = data;
        ip.length = length;
        ip.headerLength = ihl;
        ip.protocol = data[9] & 0xFF;
        ip.srcIp = Arrays.copyOfRange(data, 12, 16);
        ip.dstIp = Arrays.copyOfRange(data, 16, 20);
        ip.payloadOffset = ihl;
        ip.payloadLength = length - ihl;
        return ip;
    }

    public static byte[] buildIpv4Udp(byte[] srcIp, byte[] dstIp,
                                      int srcPort, int dstPort,
                                      byte[] payload) {
        int udpLen = 8 + payload.length;
        int ipLen = 20 + udpLen;
        byte[] pkt = new byte[ipLen];

        // IP header
        pkt[0] = 0x45;
        pkt[1] = 0;
        pkt[2] = (byte) ((ipLen >> 8) & 0xFF);
        pkt[3] = (byte) (ipLen & 0xFF);
        pkt[8] = 64;
        pkt[9] = 17; // UDP
        System.arraycopy(srcIp, 0, pkt, 12, 4);
        System.arraycopy(dstIp, 0, pkt, 16, 4);

        int ipSum = 0;
        for (int i = 0; i < 20; i += 2) {
            ipSum += ((pkt[i] & 0xFF) << 8) | (pkt[i + 1] & 0xFF);
        }
        while ((ipSum >> 16) != 0) ipSum = (ipSum & 0xFFFF) + (ipSum >> 16);
        ipSum = ~ipSum & 0xFFFF;
        pkt[10] = (byte) ((ipSum >> 8) & 0xFF);
        pkt[11] = (byte) (ipSum & 0xFF);

        // UDP header
        pkt[20] = (byte) ((srcPort >> 8) & 0xFF);
        pkt[21] = (byte) (srcPort & 0xFF);
        pkt[22] = (byte) ((dstPort >> 8) & 0xFF);
        pkt[23] = (byte) (dstPort & 0xFF);
        pkt[24] = (byte) ((udpLen >> 8) & 0xFF);
        pkt[25] = (byte) (udpLen & 0xFF);
        System.arraycopy(payload, 0, pkt, 28, payload.length);

        // UDP checksum (pseudo-header + UDP)
        byte[] pseudo = new byte[12 + udpLen];
        System.arraycopy(srcIp, 0, pseudo, 0, 4);
        System.arraycopy(dstIp, 0, pseudo, 4, 4);
        pseudo[8] = 0;
        pseudo[9] = 17;
        pseudo[10] = (byte) ((udpLen >> 8) & 0xFF);
        pseudo[11] = (byte) (udpLen & 0xFF);
        System.arraycopy(pkt, 20, pseudo, 12, udpLen);

        int udpSum = 0;
        for (int i = 0; i < pseudo.length; i += 2) {
            int hi = pseudo[i] & 0xFF;
            int lo = (i + 1 < pseudo.length) ? (pseudo[i + 1] & 0xFF) : 0;
            udpSum += (hi << 8) | lo;
        }
        while ((udpSum >> 16) != 0) udpSum = (udpSum & 0xFFFF) + (udpSum >> 16);
        udpSum = ~udpSum & 0xFFFF;
        if (udpSum == 0) udpSum = 0xFFFF;
        pkt[26] = (byte) ((udpSum >> 8) & 0xFF);
        pkt[27] = (byte) (udpSum & 0xFF);

        return pkt;
    }
}