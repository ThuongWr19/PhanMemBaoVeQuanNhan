package vn.quankhu.baove.app.api.dto;

public class LoginRequest {
    public String username;
    public String password;
    public LoginRequest(String u, String p) { this.username = u; this.password = p; }
}
