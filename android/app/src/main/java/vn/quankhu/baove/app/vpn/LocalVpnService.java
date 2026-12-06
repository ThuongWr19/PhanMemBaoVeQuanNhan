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
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.util.Log;
import android.widget.Toast;

import androidx.core.app.NotificationCompat;
import androidx.core.app.ServiceCompat;

import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import vn.quankhu.baove.app.MainActivity;
import vn.quankhu.baove.app.R;
import vn.quankhu.baove.app.admin.AdminManager;
import vn.quankhu.baove.app.api.ApiClient;
import vn.quankhu.baove.app.api.dto.HeartbeatRequest;
import vn.quankhu.baove.app.api.dto.HeartbeatResponse;
import vn.quankhu.baove.app.data.AppDatabase;
import vn.quankhu.baove.app.data.BlockedDomainDao;
import vn.quankhu.baove.app.data.EventQueue;
import vn.quankhu.baove.app.rule.BlocklistFilter;
import vn.quankhu.baove.app.rule.Rule2Min;
import vn.quankhu.baove.app.util.DeviceInfo;
import vn.quankhu.baove.app.util.Prefs;

@SuppressLint("VpnServicePolicy")
public class LocalVpnService extends VpnService {
    private static final String TAG = "LocalVpnService";
    public static final String ACTION_START = "vn.quankhu.baove.app.VPN_START";
    public static final String ACTION_STOP  = "vn.quankhu.baove.app.VPN_STOP";

    private static final String CHANNEL_ID = "vpn_status_channel";
    private static final int NOTIFICATION_ID = 1001;

    private static final String TUN_IP  = "10.0.0.2";
    private static final String FAKE_DNS = "10.0.0.1";
    private static final String UPSTREAM_DNS = "8.8.8.8";
    private static final long HEARTBEAT_MS = 5 * 60 * 1000L;

    private ParcelFileDescriptor tunFd;
    private Thread vpnThread;
    private volatile boolean running = false;

    private final AtomicInteger blockedCount = new AtomicInteger(0);
    private final AtomicInteger totalQueries = new AtomicInteger(0);

    private List<String> blocklistCache;
    private long lastBlocklistRefresh = 0L;

    private final Handler heartbeatHandler = new Handler(Looper.getMainLooper());
    private final Runnable heartbeatRunnable = new Runnable() {
        @Override public void run() {
            if (!running) return;
            sendHeartbeat();
            heartbeatHandler.postDelayed(this, HEARTBEAT_MS);
        }
    };

    @Override public void onCreate() { super.onCreate(); createNotificationChannel(); }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            EventQueue.enqueue(this, "VPN_OFF", "RED", null, null,
                    "{\"via\":\"user_stop\"}");
            stopVpn();
            return START_NOT_STICKY;
        }

        if(!isWeekend()){
            Log.w(TAG, "Ngoài khung giờ cuối tuần -> Từ chối bật VPN");
            Toast.makeText(this, "Chỉ bật bảo vệ vào cuối tuần (T7, CN)", Toast.LENGTH_LONG).show();
            Prefs.setVpnRunning(this, false);
            stopSelf();
            return START_NOT_STICKY;
        }

        startVpn();
        return START_STICKY;
    }

    @Override public void onRevoke() {
        Log.w(TAG, "VPN revoked by system");
        EventQueue.enqueue(this, "VPN_OFF", "RED", null, null,
                "{\"via\":\"onRevoke\"}");
        stopVpn();
        super.onRevoke();
    }

    @Override public void onDestroy() { stopVpn(); super.onDestroy(); }

    private void startVpn() {
        if (running) return;
        try {
            Builder b = new Builder();
            b.setSession("BaoVeQN");
            b.addAddress(TUN_IP, 32);
            b.addDnsServer(FAKE_DNS);
            b.addRoute(FAKE_DNS, 32);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) b.setMetered(false);

            tunFd = b.establish();
            if (tunFd == null) {
                Log.e(TAG, "establish() null");
                Prefs.setVpnRunning(this, false);
                stopSelf();
                return;
            }

            running = true;
            blockedCount.set(0); totalQueries.set(0);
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

            heartbeatHandler.postDelayed(heartbeatRunnable, HEARTBEAT_MS);
            Log.i(TAG, "VPN started");
        } catch (Exception e) {
            Log.e(TAG, "startVpn fail", e);
            Prefs.setVpnRunning(this, false);
            stopSelf();
        }
    }

    private void stopVpn() {
        running = false;
        Prefs.setVpnRunning(this, false);
        heartbeatHandler.removeCallbacks(heartbeatRunnable);
        if (vpnThread != null) { vpnThread.interrupt(); vpnThread = null; }
        try { if (tunFd != null) { tunFd.close(); tunFd = null; } } catch (Exception ignored) {}
        try { stopForeground(STOP_FOREGROUND_REMOVE); } catch (Exception ignored) {}
        stopSelf();
    }

    private void vpnLoop() {
        FileInputStream in; FileOutputStream out;
        try {
            in = new FileInputStream(tunFd.getFileDescriptor());
            out = new FileOutputStream(tunFd.getFileDescriptor());
        } catch (Exception e) { Log.e(TAG, "open tun", e); return; }

        BlockedDomainDao dao = AppDatabase.get(this).blocklistDao();
        byte[] buf = new byte[32768];

        while (running) {
            try {
                int len = in.read(buf);
                if (len <= 0) continue;

                IpPacket.Ipv4 ip = IpPacket.parseIpv4(buf, len);
                if (ip == null) continue;

                if(ip.protocol == 6 || ip.protocol == 17){
                    if(ip.payloadLength >= 4){
                        int dstPort = ((buf[ip.payloadOffset + 2] & 0xFF) << 8) | (buf[ip.payloadOffset + 3] & 0xFF);
                        if( dstPort == 853){
                            Log.w(TAG, "Đã chặn gói tin DoT (Port 853)");
                            continue;
                        }
                    }
                }

                if (ip.protocol != 17) continue;
                if (ip.payloadLength < 8) continue;

                int srcPort = ((buf[ip.payloadOffset] & 0xFF) << 8) | (buf[ip.payloadOffset + 1] & 0xFF);
                int dstPort = ((buf[ip.payloadOffset + 2] & 0xFF) << 8) | (buf[ip.payloadOffset + 3] & 0xFF);
                if (dstPort != 53) continue;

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
                    } catch (Exception e) {
                        blocklistCache = Collections.emptyList();
                    }
                }

                boolean blocked = BlocklistFilter.isBlocked(q.domain, blocklistCache);

                byte[] response;
                if (blocked) {
                    blockedCount.incrementAndGet();
                    Log.i(TAG, "BLOCKED " + q.domain);

                    // Rule 2 phút
                    Rule2Min.Result r = Rule2Min.get().onBlockedQuery(currentWindowKey());
                    switch (r) {
                        case BLOCKED_VISIT:
                            EventQueue.enqueue(this, "BLOCKED_VISIT", "RECORD",
                                    q.domain, null, "{}");
                            break;
                        case DELIBERATE_ACCESS:
                            EventQueue.enqueue(this, "DELIBERATE_ACCESS", "RED",
                                    q.domain, null, "{}");
                            updateNotification();
                            break;
                        case NAIVE_REPEAT_3:
                            EventQueue.enqueue(this, "NAIVE_REPEAT_3", "YELLOW",
                                    q.domain, null, "{}");
                            break;
                        case NONE:
                        default: break;
                    }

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
                Log.w(TAG, "loop err", e);
            }
        }
        Log.i(TAG, "loop end. total=" + totalQueries.get() + " blocked=" + blockedCount.get());
    }

    private String currentWindowKey() {
        java.util.Calendar c = java.util.Calendar.getInstance();
        int week = c.get(java.util.Calendar.WEEK_OF_YEAR);
        int year = c.get(java.util.Calendar.YEAR);
        return year + "-W" + week;
    }

    private byte[] forwardDns(byte[] query, int length) {
        DatagramSocket sock = null;
        try {
            sock = new DatagramSocket();
            protect(sock);
            sock.setSoTimeout(3000);
            InetAddress dns = InetAddress.getByName(UPSTREAM_DNS);
            sock.send(new DatagramPacket(query, length, dns, 53));
            byte[] rbuf = new byte[2048];
            DatagramPacket resp = new DatagramPacket(rbuf, rbuf.length);
            sock.receive(resp);
            return Arrays.copyOf(rbuf, resp.getLength());
        } catch (Exception e) { return null; }
        finally { if (sock != null) sock.close(); }
    }

    private void sendHeartbeat() {
        String machineCode = Prefs.getMachineCode(this);
        String qrSig = Prefs.getQrSignature(this);
        if (machineCode == null || qrSig == null) return;

        EventQueue.flush(this);

        HeartbeatRequest req = new HeartbeatRequest(
                machineCode, qrSig,
                DeviceInfo.battery(this),
                DeviceInfo.network(this),
                "1.0.0",
                Prefs.getBlocklistVersion(this),
                "ON",
                AdminManager.isActive(this) ? "ON" : "OFF"
        );
        try {
            ApiClient.get(this).postHeartbeat(req).enqueue(new Callback<HeartbeatResponse>() {
                @Override public void onResponse(Call<HeartbeatResponse> call, Response<HeartbeatResponse> res) {
                    Log.d(TAG, "heartbeat " + res.code());
                }
                @Override public void onFailure(Call<HeartbeatResponse> call, Throwable t) {
                    Log.w(TAG, "heartbeat fail " + t.getMessage());
                }
            });
        } catch (Exception ignored) {}
    }

    private void updateNotification() {
        try {
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.notify(NOTIFICATION_ID, buildNotification());
        } catch (Exception ignored) {}
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL_ID, "Trạng thái bảo vệ VPN", NotificationManager.IMPORTANCE_LOW);
            ch.setDescription("Hiển thị khi VPN đang bảo vệ điện thoại");
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.createNotificationChannel(ch);
        }
    }

    private Notification buildNotification() {
        Intent open = new Intent(this, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this, 0, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("Bảo vệ quân nhân")
                .setContentText("Đã chặn " + blockedCount.get() + " truy vấn")
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentIntent(pi)
                .setOngoing(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build();
    }

    private boolean isWeekend(){
        Calendar c = Calendar.getInstance();
        int day = c.get(Calendar.DAY_OF_WEEK);
        return day == Calendar.SATURDAY || day == Calendar.SUNDAY;
    }
}