package vn.quankhu.baove.app.api;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.Path;
import vn.quankhu.baove.app.api.dto.BlocklistResponse;
import vn.quankhu.baove.app.api.dto.EventBatchRequest;
import vn.quankhu.baove.app.api.dto.EventBatchResponse;
import vn.quankhu.baove.app.api.dto.HeartbeatRequest;
import vn.quankhu.baove.app.api.dto.HeartbeatResponse;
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
}