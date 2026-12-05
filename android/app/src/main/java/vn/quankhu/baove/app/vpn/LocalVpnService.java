package vn.quankhu.baove.app.vpn;

import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.net.VpnService;
import android.os.Build;
import android.os.ParcelFileDescriptor;
import android.util.Log;

import androidx.core.app.NotificationCompat;
import androidx.core.app.ServiceCompat;

import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import vn.quankhu.baove.app.MainActivity;
import vn.quankhu.baove.app.R;
import vn.quankhu.baove.app.data.AppDatabase;
import vn.quankhu.baove.app.data.BlockedDomainDao;
import vn.quankhu.baove.app.util.Prefs;

@SuppressLint("VpnServicePolicy")
public class LocalVpnService extends VpnService {
    private static final String TAG = "LocalVpnService";
    public static final String ACTION_START = "vn.quankhu.baove.app.VPN_START";
    public static final String ACTION_STOP  = "vn.quankhu.baove.app.VPN_STOP";

    private static final String CHANNEL_ID = "vpn_status_channel";
    private static final int NOTIFICATION_ID = 1001;

    // Tunnel sẽ có IP 10.0.0.2; DNS hệ thống bị override sang 10.0.0.1
    private static final String TUN_IP  = "10.0.0.2";
    private static final String FAKE_DNS = "10.0.0.1";
    private static final String UPSTREAM_DNS = "8.8.8.8";

    private ParcelFileDescriptor tunFd;
    private Thread vpnThread;
    private volatile boolean running = false;

    private final AtomicInteger blockedCount = new AtomicInteger(0);
    private final AtomicInteger totalQueries = new AtomicInteger(0);

    private List<String> blocklistCache;
    private long lastBlocklistRefresh = 0L;

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            Log.i(TAG, "Stop requested");
            stopVpn();
            return START_NOT_STICKY;
        }
        Log.i(TAG, "Start requested");
        startVpn();
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        Log.i(TAG, "onDestroy");
        stopVpn();
        super.onDestroy();
    }

    // ------------------------------------------------------------------
    // Start / Stop
    // ------------------------------------------------------------------
    private void startVpn() {
        if (running) {
            Log.i(TAG, "already running");
            return;
        }
        try {
            Builder b = new Builder();
            b.setSession("BaoVeQN");
            b.addAddress(TUN_IP, 32);
            b.addDnsServer(FAKE_DNS);
            b.addRoute(FAKE_DNS, 32);

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                b.setMetered(false);
            }

            tunFd = b.establish();
            if (tunFd == null) {
                Log.e(TAG, "establish() returned null - VPN permission denied?");
                Prefs.setVpnRunning(this, false);
                stopSelf();
                return;
            }

            running = true;
            blockedCount.set(0);
            totalQueries.set(0);
            Prefs.setVpnRunning(this, true);

            Notification n = buildNotification();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceCompat.startForeground(this, NOTIFICATION_ID, n,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            } else {
                startForeground(NOTIFICATION_ID, n);
            }

            vpnThread = new Thread(this::vpnLoop, "vpn-loop");
            vpnThread.start();
            Log.i(TAG, "VPN started, tunnel established");
        } catch (Exception e) {
            Log.e(TAG, "startVpn failed", e);
            Prefs.setVpnRunning(this, false);
            stopSelf();
        }
    }

    private void stopVpn() {
        running = false;
        Prefs.setVpnRunning(this, false);
        if (vpnThread != null) {
            vpnThread.interrupt();
            vpnThread = null;
        }
        try {
            if (tunFd != null) {
                tunFd.close();
                tunFd = null;
            }
        } catch (Exception ignored) {}
        try {
            stopForeground(STOP_FOREGROUND_REMOVE);
        } catch (Exception ignored) {}
        stopSelf();
    }

    // ------------------------------------------------------------------
    // Main loop: đọc packet từ tun, xử lý DNS, ghi response
    // ------------------------------------------------------------------
    private void vpnLoop() {
        FileInputStream in;
        FileOutputStream out;
        try {
            in = new FileInputStream(tunFd.getFileDescriptor());
            out = new FileOutputStream(tunFd.getFileDescriptor());
        } catch (Exception e) {
            Log.e(TAG, "cannot open tun streams", e);
            return;
        }

        BlockedDomainDao dao = AppDatabase.get(this).blocklistDao();
        byte[] buf = new byte[32768];

        while (running) {
            try {
                int len = in.read(buf);
                if (len <= 0) continue;

                IpPacket.Ipv4 ip = IpPacket.parseIpv4(buf, len);
                if (ip == null) continue;
                if (ip.protocol != 17) continue;   // chỉ UDP
                if (ip.payloadLength < 8) continue;

                int srcPort = ((buf[ip.payloadOffset] & 0xFF) << 8) | (buf[ip.payloadOffset + 1] & 0xFF);
                int dstPort = ((buf[ip.payloadOffset + 2] & 0xFF) << 8) | (buf[ip.payloadOffset + 3] & 0xFF);
                if (dstPort != 53) continue;       // chỉ DNS

                int dnsOffset = ip.payloadOffset + 8;
                int dnsLen = ip.payloadLength - 8;
                byte[] dnsData = Arrays.copyOfRange(buf, dnsOffset, dnsOffset + dnsLen);

                DnsPacket.Query q = DnsPacket.parse(dnsData, dnsLen);
                if (q == null) continue;

                totalQueries.incrementAndGet();

                long now = System.currentTimeMillis();
                if (blocklistCache == null || now - lastBlocklistRefresh > 60_000) {
                    try {
                        blocklistCache = dao.getAllDomains();
                        lastBlocklistRefresh = now;
                        Log.i(TAG, "blocklist refreshed: " +
                                (blocklistCache == null ? 0 : blocklistCache.size()) + " domains");
                    } catch (Exception e) {
                        Log.w(TAG, "cannot load blocklist", e);
                        blocklistCache = Collections.emptyList();
                    }
                }

                boolean blocked = isBlocked(q.domain);

                byte[] response;
                if (blocked) {
                    blockedCount.incrementAndGet();
                    Log.i(TAG, "BLOCKED " + q.domain + " (total=" + blockedCount.get() + ")");
                    response = DnsPacket.nxdomain(q);
                } else {
                    response = forwardDns(dnsData, dnsLen);
                    if (response == null) continue;
                }

                byte[] replyIp = IpPacket.buildIpv4Udp(
                        ip.dstIp, ip.srcIp, 53, srcPort, response);
                out.write(replyIp);
            } catch (Exception e) {
                if (!running) break;
                Log.w(TAG, "loop error", e);
            }
        }
        Log.i(TAG, "loop ended. total=" + totalQueries.get() + " blocked=" + blockedCount.get());
    }

    private boolean isBlocked(String domain) {
        if (domain == null || blocklistCache == null || blocklistCache.isEmpty()) return false;
        for (String d : blocklistCache) {
            if (d == null || d.isEmpty()) continue;
            if (domain.equals(d)) return true;
            if (domain.endsWith("." + d)) return true;
        }
        return false;
    }

    private byte[] forwardDns(byte[] query, int length) {
        DatagramSocket sock = null;
        try {
            sock = new DatagramSocket();
            protect(sock);                 // không bị loop qua tun
            sock.setSoTimeout(3000);
            InetAddress dns = InetAddress.getByName(UPSTREAM_DNS);
            DatagramPacket out = new DatagramPacket(query, length, dns, 53);
            sock.send(out);
            byte[] rbuf = new byte[2048];
            DatagramPacket resp = new DatagramPacket(rbuf, rbuf.length);
            sock.receive(resp);
            return Arrays.copyOf(rbuf, resp.getLength());
        } catch (Exception e) {
            Log.w(TAG, "forwardDns failed", e);
            return null;
        } finally {
            if (sock != null) sock.close();
        }
    }

    // ------------------------------------------------------------------
    // Notification
    // ------------------------------------------------------------------
    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL_ID, "Trạng thái bảo vệ VPN",
                    NotificationManager.IMPORTANCE_LOW);
            ch.setDescription("Hiển thị khi VPN đang bảo vệ điện thoại");
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.createNotificationChannel(ch);
        }
    }

    private Notification buildNotification() {
        Intent open = new Intent(this, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this, 0, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        String text = "VPN đang chạy — đã chặn " + blockedCount.get() + " truy vấn";

        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("Bảo vệ quân nhân")
                .setContentText(text)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentIntent(pi)
                .setOngoing(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build();
    }
}