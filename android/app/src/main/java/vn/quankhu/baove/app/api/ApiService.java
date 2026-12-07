package vn.quankhu.baove.app.api;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.POST;
import retrofit2.http.Path;
import vn.quankhu.baove.app.api.dto.BlocklistResponse;
import vn.quankhu.baove.app.api.dto.EventBatchRequest;
import vn.quankhu.baove.app.api.dto.EventBatchResponse;
import vn.quankhu.baove.app.api.dto.HeartbeatRequest;
import vn.quankhu.baove.app.api.dto.HeartbeatResponse;
import vn.quankhu.baove.app.api.dto.LoginRequest;
import vn.quankhu.baove.app.api.dto.LoginResponse;
import vn.quankhu.baove.app.api.dto.OtpVerifyRequest;
import vn.quankhu.baove.app.api.dto.OtpVerifyResponse;
import vn.quankhu.baove.app.api.dto.RegisterRequest;
import vn.quankhu.baove.app.api.dto.RegisterResponse;
import vn.quankhu.baove.app.api.dto.UnitDto;

public interface ApiService {
    @GET("/api/public/units")
    Call<List<UnitDto>> getUnits();

    @POST("/api/public/registrations")
    Call<RegisterResponse> register(@Body RegisterRequest req);

    @GET("/api/public/registrations/status/{machineCode}")
    Call<RegisterResponse> status(@Path("machineCode") String machineCode);

    @GET("/api/public/blocklist")
    Call<BlocklistResponse> getBlocklist();

    @POST("/api/public/events")
    Call<EventBatchResponse> postEvents(@Body EventBatchRequest req);

    @POST("/api/public/heartbeat")
    Call<HeartbeatResponse> postHeartbeat(@Body HeartbeatRequest req);

    @POST("/api/auth/login")
    Call<LoginResponse> login(@Body LoginRequest req);

    @POST("/api/auth/otp")
    Call<OtpVerifyResponse> verifyOtp(@Body OtpVerifyRequest req);

    @POST("/api/cb1/alerts/{id}/ack")
    Call<Void> ackAlert(@Header("Authorization") String bearerToken, @Path("id") long id, @Body java.util.Map<String, String> body);

    @POST("/api/cb1/alerts/{id}/confiscate")
    Call<Void> confiscateAlert(@Header("Authorization") String bearerToken, @Path("id") long id, @Body java.util.Map<String, String> body);

    @GET("/api/cb1/registrations")
    Call<List<vn.quankhu.baove.app.api.dto.RegistrationListItemDto>> getRegistrations(
            @Header("Authorization") String bearerToken,
            @retrofit2.http.Query("status") String status);
}