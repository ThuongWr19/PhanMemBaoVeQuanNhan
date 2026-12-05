package vn.quankhu.baove.app.api.dto;

import java.util.List;

public class HeartbeatResponse {
    public boolean ok;
    public List<Command> commands;

    public static class Command {
        public String type;
        public String payload;
    }
}