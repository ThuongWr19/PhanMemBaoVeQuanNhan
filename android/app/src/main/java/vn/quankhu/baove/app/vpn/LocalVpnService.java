package vn.quankhu.baove.app.vpn;

import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.IntentFilter;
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
import androidx.core.content.ContextCompat;

import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import vn.quankhu.baove.app.MainActivity;
import vn.quankhu.baove.app.R;
import vn.quankhu.baove.app.ShutdownReceiver;
import vn.quankhu.baove.app.admin.AdminManager;
import vn.quankhu.baove.app.api.ApiClient;
import vn.quankhu.baove.app.api.dto.HeartbeatRequest;
import vn.quankhu.baove.app.api.dto.HeartbeatResponse;
import vn.quankhu.baove.app.data.AppDatabase;
import vn.quankhu.baove.app.command.CommandHandler;
import vn.quankhu.baove.app.data.BlockedDomain;
import vn.quankhu.baove.app.data.BlockedDomainDao;
import vn.quankhu.baove.app.data.EventQueue;
import vn.quankhu.baove.app.rule.BlocklistFilter;
import vn.quankhu.baove.app.rule.Rule2Min;
import vn.quankhu.baove.app.util.BlockCategories;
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

    public static final String EXTRA_FORCE_TEST = "vn.quankhu.baove.app.EXTRA_FORCE_TEST";

    private boolean forceTest = false;

    private long lastNotificationTime = 0L;

    private ParcelFileDescriptor tunFd;
    private Thread vpnThread;
    private volatile boolean running = false;

    private final AtomicInteger blockedCount = new AtomicInteger(0);
    private final AtomicInteger totalQueries = new AtomicInteger(0);

    private Map<String, String> blocklistCache; // tên miền -> nhóm
    private long lastBlocklistRefresh = 0L;
    private static volatile boolean SERVICE_RUNNING = false;

    private final ShutdownReceiver shutdownReceiver = new ShutdownReceiver();
    private final Handler heartbeatHandler = new Handler(Looper.getMainLooper());
    private final Runnable heartbeatRunnable = new Runnable() {
        @Override public void run() {
            if (!running) return;
            if (!isWeekend()) {
                // Hết khung theo lịch đã lưu: hỏi lại server phòng khi khung được gia hạn, rồi mới tắt.
                vn.quankhu.baove.app.schedule.WeekendClock.sync(LocalVpnService.this, () -> {
                    if (!running) return;
                    if (isWeekend()) heartbeatHandler.postDelayed(this, HEARTBEAT_MS);
                    else stopVpn();
                });
                return;
            }
            sendHeartbeat();
            heartbeatHandler.postDelayed(this, HEARTBEAT_MS);
        }
    };

    public static boolean isRunning() {
        return SERVICE_RUNNING;
    }

    private final java.util.concurrent.ExecutorService dnsExecutor = java.util.concurrent.Executors.newFixedThreadPool(4);

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();

        // Khởi tạo Rule2Min có persist trạng thái
        Rule2Min.init(this);
        EventQueue.registerNetworkCallback(this);

        // Từ Android 9, tín hiệu tắt nguồn chỉ tới receiver đăng ký lúc chạy, không tới manifest.
        ContextCompat.registerReceiver(this, shutdownReceiver,
                new IntentFilter(Intent.ACTION_SHUTDOWN), ContextCompat.RECEIVER_NOT_EXPORTED);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {

        Notification n = buildNotification();
        if(Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE){
            ServiceCompat.startForeground(this, NOTIFICATION_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NOTIFICATION_ID, n);
        }

        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            if (!Prefs.isReleased(this)) {
                EventQueue.enqueue(this, "VPN_OFF", "RED", null, null, "{\"via\":\"user_stop\"}");
                Prefs.appendPersonalEvent(this, "• Tắt VPN bảo vệ (Đã báo cán bộ)");
                showProtectionOffAlert("Tắt VPN chặn web");
            }
            stopVpn();
            return START_NOT_STICKY;
        }

        boolean requestedForceTest = intent != null
                && intent.getBooleanExtra(EXTRA_FORCE_TEST, false);

        forceTest = requestedForceTest && vn.quankhu.baove.app.BuildConfig.DEBUG;

        if (!forceTest && !isWeekend()) {
            Log.w(TAG, "Ngoài khung giờ cuối tuần -> Từ chối bật VPN");

            new Handler(Looper.getMainLooper()).post(() ->
                    Toast.makeText(this, "Ngoài giờ bảo vệ", Toast.LENGTH_SHORT).show()
            );

            stopVpn();
            return START_NOT_STICKY;
        }

        if (forceTest) {
            Log.w(TAG, "VPN đang chạy ở chế độ thử nghiệm ngoài khung");

            new Handler(Looper.getMainLooper()).post(() ->
                    Toast.makeText(
                            this,
                            "Đang chạy thử nghiệm ngoài khung cuối tuần",
                            Toast.LENGTH_SHORT
                    ).show()
            );
        }

        startVpn();
        return START_STICKY;
    }

    @Override
    public void onRevoke() {
        Log.w(TAG, "VPN revoked by system");
        if (!Prefs.isReleased(this)) {
            EventQueue.enqueue(this, "VPN_OFF", "RED", null, null, "{\"via\":\"onRevoke\"}");
            Prefs.appendPersonalEvent(this, "• Ngắt kết nối VPN (Đã báo cán bộ)");
            showProtectionOffAlert("Tắt VPN hoặc bị ứng dụng VPN khác chiếm quyền");
        }
        stopVpn();
        super.onRevoke();
    }

    @Override
    public void onDestroy() {
        stopVpn();
        SERVICE_RUNNING = false;
        try { unregisterReceiver(shutdownReceiver); } catch (Exception ignored) {}
        super.onDestroy();
    }

    private void startVpn() {
        if (running) return;
        if (Prefs.isReleased(this)) {
            Log.i(TAG, "Máy đã được phép gỡ -> không bật lại VPN");
            stopVpn();
            return;
        }
        try {
            Builder b = new Builder();
            b.setSession("BaoVeQN");
            b.addAddress(TUN_IP, 32);
            b.addDnsServer(FAKE_DNS);
            b.addRoute(FAKE_DNS, 32);
            b.addRoute("8.8.8.8", 32);
            b.addRoute("8.8.4.4", 32);
            b.addRoute("1.1.1.1", 32);
            b.addRoute("1.0.0.1", 32);
            b.addRoute("9.9.9.9", 32);
            // Thêm các DNS mã hóa phổ biến khác
            b.addRoute("149.112.112.112", 32); // Quad9
            b.addRoute("94.140.14.14", 32);   // AdGuard
            b.addRoute("94.140.15.15", 32);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) b.setMetered(false);

            tunFd = b.establish();
            if (tunFd == null) {
                SERVICE_RUNNING = false;
                Log.e(TAG, "establish() null");
                Prefs.setVpnRunning(this, false);
                stopSelf();
                return;
            }

            running = true;
            SERVICE_RUNNING = true;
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

            if (!forceTest) {
                heartbeatHandler.postDelayed(heartbeatRunnable, HEARTBEAT_MS);
            }
            Log.i(TAG, "VPN started");
        } catch (Exception e) {
            Log.e(TAG, "startVpn fail", e);
            Prefs.setVpnRunning(this, false);
            stopSelf();
        }
    }

    private void stopVpn() {
        running = false;
        SERVICE_RUNNING = false;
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
                if (len <= 0){
                    if(len == -1){
                        Log.w(TAG, "TUN file descriptor bị đóng. Dừng VPN");
                        break;
                    }
                    Thread.sleep(100);
                    continue;
                }

                IpPacket.Ipv4 ip = IpPacket.parseIpv4(buf, len);
                if (ip == null) continue;

                // Lấy IP đích
                String dstIpStr = (ip.dstIp[0] & 0xFF) + "." + (ip.dstIp[1] & 0xFF) + "." + (ip.dstIp[2] & 0xFF) + "." + (ip.dstIp[3] & 0xFF);

                // Lấy Port đích (dựa vào protocol)
                if (ip.payloadLength < 4) continue;
                int srcPort = ((buf[ip.payloadOffset] & 0xFF) << 8) | (buf[ip.payloadOffset + 1] & 0xFF);
                int dstPort = ((buf[ip.payloadOffset + 2] & 0xFF) << 8) | (buf[ip.payloadOffset + 3] & 0xFF);

                // 1. Chặn DNS mã hóa (DoT - Port 853) cho cả TCP và UDP
                if (dstPort == 853) {
                    if (!dstIpStr.equals("10.0.0.1")) {
                        Log.w(TAG, "Đã chặn gói tin DoT (Port 853) tới " + dstIpStr);
                        continue;
                    }
                }

                // 2. Chặn DoH (DNS over HTTPS) - Gửi tới IP của Google/Cloudflare trên cổng 443
                if (dstPort == 443) {
                    if (dstIpStr.equals("8.8.8.8") || dstIpStr.equals("8.8.4.4") ||
                            dstIpStr.equals("1.1.1.1") || dstIpStr.equals("1.0.0.1") ||
                            dstIpStr.equals("9.9.9.9")) {
                        Log.w(TAG, "Đã chặn DoH (HTTPS) tới " + dstIpStr);
                        continue; // Drop gói tin, không forward
                    }
                }

                // 3. Chặn DNS qua TCP (Port 53) để ép trình duyệt dùng UDP
                if (ip.protocol == 6 && dstPort == 53) {
                    Log.w(TAG, "Đã chặn DNS qua TCP");
                    continue;
                }

                // Chỉ xử lý tiếp nếu là UDP và Port 53
                if (ip.protocol != 17) continue;
                if (ip.payloadLength < 8) continue;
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
                        Map<String, String> fresh = new HashMap<>();
                        for (BlockedDomain b : dao.getAll()) fresh.put(b.domain, b.category);
                        blocklistCache = fresh;
                        lastBlocklistRefresh = now;
                    } catch (Exception e) {
                        blocklistCache = Collections.emptyMap();
                    }
                }

                String matched = BlocklistFilter.findMatch(q.domain, blocklistCache);

                if (matched != null) {
                    String category = blocklistCache.get(matched);
                    blockedCount.incrementAndGet();
                    Log.i(TAG, "BLOCKED " + q.domain);

                    Rule2Min.Result r = Rule2Min.get().onBlockedQuery(currentWindowKey());
                    switch (r) {
                        case BLOCKED_VISIT:
                            EventQueue.enqueue(
                                    this,
                                    "BLOCKED_VISIT",
                                    "RECORD",
                                    q.domain,
                                    BlockCategories.codeOrNull(category),
                                    violationDetail()
                            );

                            Prefs.appendPersonalEvent(
                                    this,
                                    "• Chặn truy cập: " + q.domain + " (Vào nhầm)"
                            );
                            break;

                        case DELIBERATE_ACCESS:
                            EventQueue.enqueue(
                                    this,
                                    "DELIBERATE_ACCESS",
                                    "RED",
                                    q.domain,
                                    BlockCategories.codeOrNull(category),
                                    violationDetail()
                            );

                            Prefs.appendPersonalEvent(
                                    this,
                                    "• CẢNH BÁO ĐỎ: Cố tình vào " + q.domain
                            );

                            updateNotification();
                            break;

                        case NAIVE_REPEAT_3:
                            EventQueue.enqueue(
                                    this,
                                    "NAIVE_REPEAT_3",
                                    "YELLOW",
                                    q.domain,
                                    BlockCategories.codeOrNull(category),
                                    violationDetail()
                            );

                            Prefs.appendPersonalEvent(
                                    this,
                                    "• Cảnh báo vàng: Vào nhầm ≥ 3 lần"
                            );
                            break;

                        case NONE:
                        default:
                            break;
                    }

                    showBlockNotification(q.domain, BlockCategories.label(category));

                    byte[] response = DnsPacket.nxdomain(q);
                    byte[] replyIp = IpPacket.buildIpv4Udp(ip.dstIp, ip.srcIp, 53, srcPort, response);
                    synchronized (out) {
                        out.write(replyIp);
                    }
                } else {
                    final byte[] finalDnsData = dnsData;
                    final int finalDnsLen = dnsLen;
                    final byte[] finalSrcIp = ip.dstIp;
                    final byte[] finalDstIp = ip.srcIp;
                    final int finalSrcPort = srcPort;
                    dnsExecutor.execute(() -> {
                        byte[] realResponse = forwardDns(finalDnsData, finalDnsLen);
                        if (realResponse != null) {
                            try {
                                byte[] reply = IpPacket.buildIpv4Udp(finalSrcIp, finalDstIp, 53, finalSrcPort, realResponse);
                                synchronized (out) {
                                    out.write(reply);
                                }
                            } catch (Exception ignored) {}
                        }
                    });
                }
            } catch (Exception e) {
                if (!running) break;
                Log.w(TAG, "loop err", e);
            }
        }
        Log.i(TAG, "loop end. total=" + totalQueries.get() + " blocked=" + blockedCount.get());
    }

    private String currentWindowKey() {
        String frame = vn.quankhu.baove.app.schedule.WeekendClock.getCurrentWindowKey();

        if (frame != null && !frame.isEmpty()) {
            return frame;
        }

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
                vn.quankhu.baove.app.BuildConfig.VERSION_NAME,
                Prefs.getBlocklistVersion(this),
                "ON",
                AdminManager.isActive(this) ? "ON" : "OFF"
        );
        try {
            ApiClient.get(this).postHeartbeat(req).enqueue(new Callback<HeartbeatResponse>() {
                @Override public void onResponse(Call<HeartbeatResponse> call, Response<HeartbeatResponse> res) {
                    Log.d(TAG, "heartbeat " + res.code());
                    // Server xóa lệnh khỏi hàng đợi ngay khi trả về, bỏ qua ở đây là mất lệnh.
                    if (!res.isSuccessful() || res.body() == null || res.body().commands == null) return;
                    for (HeartbeatResponse.Command cmd : res.body().commands) {
                        CommandHandler.handle(LocalVpnService.this, cmd.type, cmd.payload);
                    }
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
            NotificationChannel vpnCh = new NotificationChannel(
                    CHANNEL_ID, "Trạng thái bảo vệ VPN", NotificationManager.IMPORTANCE_LOW);
            NotificationChannel alertCh = new NotificationChannel("block_alert_channel", "Cảnh báo truy cập web cấm", NotificationManager.IMPORTANCE_HIGH);

            alertCh.setDescription("Hiển thị khi quân nhân truy cập trang web bị chặn");
            vpnCh.setDescription("Hiển thị khi VPN đang bảo vệ điện thoại");

            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null){
                nm.createNotificationChannel(vpnCh);
                nm.createNotificationChannel(alertCh);
            }
        }
    }

    private Notification buildNotification() {
        Intent open = new Intent(this, MainActivity.class);

        PendingIntent pi = PendingIntent.getActivity(
                this,
                0,
                open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT
        );

        String contentText;

        if (forceTest) {
            contentText = "Chế độ thử nghiệm · Đã chặn " + blockedCount.get() + " truy vấn";
        } else {
            contentText = "Đã chặn " + blockedCount.get() + " truy vấn";
        }

        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("Bảo vệ quân nhân")
                .setContentText(contentText)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentIntent(pi)
                .setOngoing(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build();
    }

    private void showBlockNotification(String domain, String category) {
        long now = System.currentTimeMillis();
        Prefs.saveLastBlocked(this, domain, category, now);

        if (now - lastNotificationTime < 15_000L) return;
        lastNotificationTime = now;

        Intent open = new Intent(this, vn.quankhu.baove.app.ui.BlockedWarningActivity.class);
        open.putExtra("domain", domain);
        open.putExtra("category", category);
        open.putExtra("occurredAtMs", now);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);

        PendingIntent pi = PendingIntent.getActivity(this, 10, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        NotificationCompat.Builder b = new NotificationCompat.Builder(this, "block_alert_channel")
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle("TRUY CẬP BỊ CHẶN: " + domain)
                .setContentText("Nếu tiếp tục vào trang cấm trong 2 phút, hệ thống sẽ báo cán bộ!")
                .setStyle(new NotificationCompat.BigTextStyle()
                        .bigText("Trang " + domain + " bị cấm. Chạm để xem đồng hồ 2 phút hoặc báo chặn nhầm."))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(pi)
                .setAutoCancel(true);

        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm != null) nm.notify((int) (now % 10000), b.build());
    }

    private void showProtectionOffAlert(String behavior) {
        Intent i = new Intent(this, vn.quankhu.baove.app.ui.ProtectionOffActivity.class);
        i.putExtra("behavior", behavior);
        i.putExtra("occurredAtMs", System.currentTimeMillis());
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        try { startActivity(i); } catch (Exception ignored) {}

        PendingIntent pi = PendingIntent.getActivity(this, 11, i,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        NotificationCompat.Builder b = new NotificationCompat.Builder(this, "block_alert_channel")
                .setSmallIcon(android.R.drawable.ic_dialog_alert)
                .setContentTitle("BẢO VỆ ĐÃ BỊ TẮT")
                .setContentText(behavior + " — Đã báo về cán bộ đại đội.")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(pi)
                .setAutoCancel(true);
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm != null) nm.notify(2002, b.build());
    }

    private boolean isWeekend() {
        return vn.quankhu.baove.app.schedule.WeekendClock.isActive();
    }
    private String violationDetail() {
        if (forceTest) {
            return "{\"testMode\":true}";
        }

        return "{}";
    }
}