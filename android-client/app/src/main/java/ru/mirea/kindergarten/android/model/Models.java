package ru.mirea.kindergarten.android.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class Models {
    private Models() {}

    public static final class LoginRequest {
        public String email;
        public String password;
        public String type = "NATIVE";

        public LoginRequest(String email, String password) {
            this.email = email;
            this.password = password;
        }
    }

    public static final class RegistrationCodeRequest {
        public String email;

        public RegistrationCodeRequest(String email) {
            this.email = email;
        }
    }

    public static final class RegistrationRequest {
        public String email;
        public String name;
        public String password;
        public String code;

        public RegistrationRequest(String email, String name, String password, String code) {
            this.email = email;
            this.name = name;
            this.password = password;
            this.code = code;
        }
    }

    public static final class RefreshRequest {
        public String refreshToken;
        public RefreshRequest(String refreshToken) { this.refreshToken = refreshToken; }
    }

    public static final class PasswordRequest {
        public String currentPassword;
        public String newPassword;
        public PasswordRequest(String currentPassword, String newPassword) {
            this.currentPassword = currentPassword;
            this.newPassword = newPassword;
        }
    }

    public static final class AuthResponse {
        public String userId;
        public String email;
        public String name;
        public String accessToken;
        public String refreshToken;
        public String role;
        public boolean passwordChangeRequired;
    }

    public static final class User {
        public String id;
        public String email;
        public String name;
        public boolean enabled;
        public boolean passwordChangeRequired;
        public Set<String> roles;
    }

    public static final class Page<T> {
        public List<T> content = new ArrayList<>();
        public int number;
        public int size;
        public int totalPages;
        public long totalElements;
        public boolean first;
        public boolean last;
    }

    public static final class Enrollment {
        public String id;
        public String externalCode;
        public String childFullName;
        public String parentFullName;
        public String phone;
        public String email;
        public String address;
        public String groupId;
        public String groupName;
        public String status;
        public int priorityScore;
        public boolean archived;
        public boolean hasMedicalNote;
        public String priorityLevel;
        public String createdAt;
        public String updatedAt;
        public Long version;
        public List<String> tags = new ArrayList<>();
    }

    public static final class EnrollmentRequest {
        public String externalCode;
        public String childFullName;
        public String parentFullName;
        public String phone;
        public String email;
        public String address;
        public String groupId;
        public String status;
        public Integer priorityScore;
        public boolean hasMedicalNote;
        public List<String> tags;
        public Long version;
    }

    public static final class Group {
        public String id;
        public String name;
        public boolean active;
        public String createdAt;
    }

    public static final class Analytics {
        public long total;
        public long active;
        public long archived;
        public long withMedicalNote;
        public double averagePriority;
        public Map<String, Long> byGroup;
        public Map<String, Long> byStatus;
        public Map<String, Long> byPriorityBucket;
    }

    public static final class Note {
        public String id;
        public String authorId;
        public String authorName;
        public String message;
        public boolean pinned;
        public String createdAt;
        public String updatedAt;
    }

    public static final class NoteRequest {
        public String message;
        public boolean pinned;
        public NoteRequest(String message, boolean pinned) {
            this.message = message;
            this.pinned = pinned;
        }
    }

    public static final class BulkRequest {
        public List<String> ids;
        public String action;
        public String status;
        public String tag;
        public BulkRequest(List<String> ids, String action, String status, String tag) {
            this.ids = ids;
            this.action = action;
            this.status = status;
            this.tag = tag;
        }
    }

    public static final class BulkResult {
        public List<String> succeeded = new ArrayList<>();
        public List<BulkFailure> failed = new ArrayList<>();
    }

    public static final class BulkFailure {
        public String id;
        public String message;
    }

    public static final class ImportPreview {
        public int validRows;
        public int invalidRows;
        public List<RowError> errors = new ArrayList<>();
    }

    public static final class RowError {
        public long row;
        public String message;
    }

    public static final class UserCreate {
        public String email;
        public String name;
        public Set<String> roles;
        public UserCreate(String email, String name, Set<String> roles) {
            this.email = email;
            this.name = name;
            this.roles = roles;
        }
    }

    public static final class UserUpdate {
        public String email;
        public String name;
        public Set<String> roles;
        public boolean enabled;
        public UserUpdate(String email, String name, Set<String> roles, boolean enabled) {
            this.email = email;
            this.name = name;
            this.roles = roles;
            this.enabled = enabled;
        }
    }

    public static final class UserCreated {
        public User user;
        public String temporaryPassword;
    }

    public static final class PasswordReset {
        public String temporaryPassword;
    }

    public static final class AuditEvent {
        public String id;
        public String userId;
        public String userEmail;
        public String eventType;
        public String entityType;
        public String entityId;
        public String occurredAt;
        public String description;
        public String correlationId;
    }

    public static final class ForecastSummary {
        public List<ForecastPoint> history = new ArrayList<>();
        public String currentMonth;
        public long currentCount;
        public long total;
        public Map<String, Long> byStatus;
        public long futureDated;
        public int requiredMonths;
        public int requiredRecords;
        public int activeMonths;
        public boolean canTrain;
        public String state;
        public ForecastResult result;
        public String trainedAt;
        public String message;
    }

    public static final class ForecastPoint {
        public String month;
        public long count;
    }

    public static final class ForecastResult {
        public double mae;
        public double baselineMae;
        public List<ForecastPoint> forecast = new ArrayList<>();
        public List<ForecastValidation> validation = new ArrayList<>();
    }

    public static final class ForecastValidation {
        public String month;
        public long actual;
        public long predicted;
        public long baseline;
    }

    public static final class PaymentSettings {
        public boolean preview;
        public String amount;
        public String currency;
    }

    public static final class Payment {
        public String id;
        public String status;
        public String amount;
        public String confirmationUrl;
        public String currency;
        public String qrContent;
    }

    public static final class BybitConnection {
        public boolean connected;
        public int retCode;
    }

    public static final class ApiError {
        public String message;
        public String error;
    }
}
