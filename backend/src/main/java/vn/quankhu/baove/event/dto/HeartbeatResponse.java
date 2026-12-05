package vn.quankhu.baove.event.dto;

import java.util.List;

public record HeartbeatResponse(boolean ok, List<Command> commands) {
    public record Command(String type, String payload) {}
}