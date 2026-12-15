package ru.mirea.kindergarten.android.net;

import java.util.List;
import java.util.Map;

import okhttp3.MultipartBody;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.Multipart;
import retrofit2.http.PATCH;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Part;
import retrofit2.http.Path;
import retrofit2.http.Query;
import retrofit2.http.QueryMap;
import ru.mirea.kindergarten.android.model.Models;

public interface KindergartenApi {
    @POST("auth/login")
    Call<Models.AuthResponse> login(@Body Models.LoginRequest request);

    @POST("auth/registration-code")
    Call<Void> requestRegistrationCode(@Body Models.RegistrationCodeRequest request);

    @POST("auth/register")
    Call<Models.AuthResponse> register(@Body Models.RegistrationRequest request);

    @POST("auth/refresh")
    Call<Models.AuthResponse> refresh(@Body Models.RefreshRequest request);

    @POST("auth/logout")
    Call<Void> logout(@Body Models.RefreshRequest request);

    @GET("auth/me")
    Call<Models.User> me();

    @POST("auth/change-password")
    Call<Void> changePassword(@Body Models.PasswordRequest request);

    @GET("analytics/summary")
    Call<Models.Analytics> analytics();

    @GET("workspace/analytics")
    Call<Models.ForecastSummary> forecast();

    @POST("workspace/analytics/train")
    Call<Models.ForecastSummary> trainForecast();

    @GET("workspace/payment-settings")
    Call<Models.PaymentSettings> paymentSettings();

    @GET("workspace/bybit/connection-check")
    Call<Models.BybitConnection> bybitConnection();

    @GET("items")
    Call<Models.Page<Models.Enrollment>> items(@QueryMap Map<String, String> filters);

    @GET("items/{id}")
    Call<Models.Enrollment> item(@Path("id") String id);

    @POST("items")
    Call<Models.Enrollment> createItem(@Body Models.EnrollmentRequest request);

    @PUT("items/{id}")
    Call<Models.Enrollment> updateItem(@Path("id") String id, @Body Models.EnrollmentRequest request);

    @DELETE("items/{id}")
    Call<Void> archiveItem(@Path("id") String id);

    @POST("items/{id}/restore")
    Call<Void> restoreItem(@Path("id") String id);

    @GET("items/{id}/payment")
    Call<Models.Payment> itemPayment(@Path("id") String id);

    @POST("items/{id}/payment")
    Call<Models.Payment> startItemPayment(@Path("id") String id, @retrofit2.http.Header("X-Device-ID") String deviceId);

    @GET("workspace/payments/{paymentId}")
    Call<Models.Payment> paymentStatus(@Path("paymentId") String paymentId);

    @DELETE("items/{id}/permanent")
    Call<Void> deleteItem(@Path("id") String id);

    @POST("items/bulk")
    Call<Models.BulkResult> bulk(@Body Models.BulkRequest request);

    @GET("items/export")
    Call<ResponseBody> exportItems(@QueryMap Map<String, String> filters);

    @Multipart
    @POST("items/import/preview")
    Call<Models.ImportPreview> previewImport(@Part MultipartBody.Part file);

    @Multipart
    @POST("items/import/apply")
    Call<Integer> applyImport(@Query("updateExisting") boolean updateExisting, @Part MultipartBody.Part file);

    @GET("items/{id}/notes")
    Call<List<Models.Note>> notes(@Path("id") String id);

    @POST("items/{id}/notes")
    Call<Models.Note> createNote(@Path("id") String id, @Body Models.NoteRequest request);

    @PUT("items/{id}/notes/{noteId}")
    Call<Models.Note> updateNote(@Path("id") String id, @Path("noteId") String noteId, @Body Models.NoteRequest request);

    @DELETE("items/{id}/notes/{noteId}")
    Call<Void> deleteNote(@Path("id") String id, @Path("noteId") String noteId);

    @GET("references")
    Call<List<Models.Group>> references(@Query("includeInactive") boolean includeInactive);

    @POST("references")
    Call<Models.Group> createReference(@Body Map<String, String> request);

    @PUT("references/{id}")
    Call<Models.Group> updateReference(@Path("id") String id, @Body Map<String, String> request);

    @PATCH("references/{id}/toggle")
    Call<Models.Group> toggleReference(@Path("id") String id);

    @GET("admin/users")
    Call<Models.Page<Models.User>> users(@Query("page") int page, @Query("size") int size);

    @POST("admin/users")
    Call<Models.UserCreated> createUser(@Body Models.UserCreate request);

    @PUT("admin/users/{id}")
    Call<Models.User> updateUser(@Path("id") String id, @Body Models.UserUpdate request);

    @POST("admin/users/{id}/reset-password")
    Call<Models.PasswordReset> resetPassword(@Path("id") String id);

    @GET("admin/audit")
    Call<Models.Page<Models.AuditEvent>> audit(@Query("q") String query, @Query("page") int page, @Query("size") int size);
}
