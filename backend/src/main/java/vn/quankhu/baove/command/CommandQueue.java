package vn.quankhu.baove.command;

import org.springframework.stereotype.Component;
import vn.quankhu.baove.event.dto.HeartbeatResponse;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class CommandQueue {
    // deviceId → danh sách lệnh chờ
    private final Map<Long, Deque<HeartbeatResponse.Command>> queue =
            new ConcurrentHashMap<>();

    public void push(Long deviceId, String type, String payload) {
        queue.computeIfAbsent(deviceId, k -> new ArrayDeque<>())
                .addLast(new HeartbeatResponse.Command(type, payload));
    }

    public List<HeartbeatResponse.Command> pollForDevice(Long deviceId) {
        Deque<HeartbeatResponse.Command> dq = queue.get(deviceId);
        if (dq == null || dq.isEmpty()) return List.of();
        List<HeartbeatResponse.Command> out = new ArrayList<>(dq);
        dq.clear();
        return out;
    }
}