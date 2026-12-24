package vn.quankhu.baove.app.api;

import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.POST;
import retrofit2.http.Path;
import retrofit2.http.Query;
import vn.quankhu.baove.app.api.dto.AlertListItemDto;
import vn.quankhu.baove.app.api.dto.BlocklistResponse;
import vn.quankhu.baove.app.api.dto.AppVersionDto;
import vn.quankhu.baove.app.api.dto.CoverageDto;
import vn.quankhu.baove.app.api.dto.CoverageSummaryDto;
import vn.quankhu.baove.app.api.dto.EventBatchRequest;
import vn.quankhu.baove.app.api.dto.EventBatchResponse;
import vn.quankhu.baove.app.api.dto.FieldCheckDto;
import vn.quankhu.baove.app.api.dto.FieldCheckRequestDto;
import vn.quankhu.baove.app.api.dto.HeartbeatRequest;
import vn.quankhu.baove.app.api.dto.HeartbeatResponse;
import vn.quankhu.baove.app.api.dto.LoginRequest;
import vn.quankhu.baove.app.api.dto.LoginResponse;
import vn.quankhu.baove.app.api.dto.OtpVerifyRequest;
import vn.quankhu.baove.app.api.dto.OtpVerifyResponse;
import vn.quankhu.baove.app.api.dto.RegisterRequest;
import vn.quankhu.baove.app.api.dto.RegisterResponse;
import vn.quankhu.baove.app.api.dto.RegistrationListItemDto;
import vn.quankhu.baove.app.api.dto.RegulationResponse;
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

    @GET("/api/cb1/alerts")
    Call<List<AlertListItemDto>> getAlerts(
            @Header("Authorization") String bearerToken,
            @retrofit2.http.Query("status") String status
    );

    @POST("/api/cb1/registrations/{id}/approve")
    Call<vn.quankhu.baove.app.api.dto.RegistrationListItemDto> approveRegistration(
            @Header("Authorization") String bearerToken,
            @Path("id") long id
    );

    @POST("/api/cb1/registrations/{id}/reject")
    Call<vn.quankhu.baove.app.api.dto.RegistrationListItemDto> rejectRegistration(
            @Header("Authorization") String bearerToken,
            @Path("id") long id,
            @Body Map<String, String> body
    );

    @GET("/api/cb1/violations")
    Call<vn.quankhu.baove.app.api.dto.ViolationPageDto> getViolations(
            @Header("Authorization") String bearerToken,
            @retrofit2.http.Query("page") int page,
            @retrofit2.http.Query("size") int size,
            @retrofit2.http.Query("severity") String severity,
            @retrofit2.http.Query("keyword") String keyword
    );

    @GET("/api/cb1/soldiers/{id}")
    Call<vn.quankhu.baove.app.api.dto.SoldierDetailDto> getSoldierDetail(
            @Header("Authorization") String bearerToken,
            @Path("id") long id
    );

    @GET("/api/cb1/soldiers/{id}/violations")
    Call<vn.quankhu.baove.app.api.dto.ViolationPageDto> getSoldierViolations(
            @Header("Authorization") String bearerToken,
            @Path("id") long id,
            @retrofit2.http.Query("page") int page,
            @retrofit2.http.Query("size") int size
    );

    @POST("/api/public/commands/ack")
    retrofit2.Call<okhttp3.ResponseBody> ackCommand(@Body java.util.Map<String, String> body);

    @GET("/api/public/regulations/current")
    Call<RegulationResponse> getCurrentRegulation();

    // ===== S-05b: ghi nhận kiểm tra tận nơi =====
    @POST("api/cb1/field-checks")
    Call<FieldCheckDto> recordFieldCheck(
            @Header("Authorization") String auth,
            @Body FieldCheckRequestDto body);

    @GET("api/cb1/field-checks/latest")
    Call<FieldCheckDto> latestFieldCheck(
            @Header("Authorization") String auth,
            @Query("machineCode") String machineCode);

    @GET("api/cb1/coverage")
    Call<CoverageDto> coverage(
            @Header("Authorization") String auth);

    @GET("api/cb1/coverage/summary")
    Call<CoverageSummaryDto> coverageSummary(
            @Header("Authorization") String auth);

    @GET("api/public/app-version/latest")
    Call<AppVersionDto> latestAppVersion();
}
