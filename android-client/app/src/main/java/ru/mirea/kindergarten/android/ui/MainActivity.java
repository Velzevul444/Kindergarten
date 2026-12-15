package ru.mirea.kindergarten.android.ui;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.widget.AppCompatButton;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.gson.Gson;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import ru.mirea.kindergarten.android.model.Models;
import ru.mirea.kindergarten.android.net.ApiProvider;
import ru.mirea.kindergarten.android.net.KindergartenApi;
import ru.mirea.kindergarten.android.security.SessionManager;
import ru.mirea.kindergarten.android.util.EnrollmentPresentation;

public class MainActivity extends AppCompatActivity {
    static final String[] STATUSES = {"NEW", "REVIEW", "APPROVED", "REJECTED", "ENROLLED"};
    final Handler handler = new Handler(Looper.getMainLooper());

    SessionManager session;
    KindergartenApi api;
    LinearLayout root;
    FrameLayout body;
    Models.User currentUser;
    ActivityResultLauncher<String[]> openCsvLauncher;
    ActivityResultLauncher<String> saveCsvLauncher;
    byte[] pendingExport;
    String pendingImport;
    int itemPage;
    int userPage;
    int auditPage;
    String auditQuery = "";
    EditText itemSearch;
    EditText itemMinPriority;
    EditText itemMaxPriority;
    EditText itemTag;
    Spinner itemStatus;
    Spinner itemArchive;
    Spinner itemMedical;
    Spinner itemGroup;
    Spinner itemPriorityLevel;
    Spinner itemSort;
    Spinner itemDirection;
    TextView itemPageLabel;
    TextView selectedCount;
    EnrollmentAdapter enrollmentAdapter;
    SwipeRefreshLayout itemRefresh;
    List<Models.Group> filterGroups = new ArrayList<>();
    final Set<String> selectedItemIds = new HashSet<>();

    private AuthScreens authScreens;
    private DashboardScreens dashboardScreens;
    private EnrollmentListScreen enrollmentListScreen;
    private EnrollmentDetailScreens enrollmentDetailScreens;
    private AdminScreens adminScreens;
    private CsvTransferScreen csvTransferScreen;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        authScreens = new AuthScreens(this);
        dashboardScreens = new DashboardScreens(this);
        enrollmentListScreen = new EnrollmentListScreen(this);
        enrollmentDetailScreens = new EnrollmentDetailScreens(this);
        adminScreens = new AdminScreens(this);
        csvTransferScreen = new CsvTransferScreen(this);
        session = new SessionManager(this);
        session.setExpiredListener(() -> runOnUiThread(() -> {
            if (!isFinishing() && currentUser != null) {
                currentUser = null;
                showLogin("Сеанс завершён. Войдите снова.");
            }
        }));
        api = new ApiProvider(session).api();
        openCsvLauncher = registerForActivityResult(
                new ActivityResultContracts.OpenDocument(), csvTransferScreen::readCsv);
        saveCsvLauncher = registerForActivityResult(
                new ActivityResultContracts.CreateDocument("text/csv"), csvTransferScreen::writeCsv);

        root = Ui.vertical(this);
        root.setBackgroundColor(0xfff2f5f8);
        root.setPadding(Ui.dp(this, 18), Ui.dp(this, 8), Ui.dp(this, 18), Ui.dp(this, 8));
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, windowInsets) -> {
            Insets insets = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(
                    Ui.dp(this, 18),
                    insets.top + Ui.dp(this, 8),
                    Ui.dp(this, 18),
                    insets.bottom + Ui.dp(this, 8));
            return windowInsets;
        });
        setContentView(root);
        restoreSession();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (currentUser == null) {
            super.onBackPressed();
        } else {
            showHome();
        }
    }

    private void restoreSession() {
        if (!session.hasRefreshToken()) {
            showLogin(null);
            return;
        }
        try {
            String refreshToken = session.refreshToken();
            execute(api.refresh(new Models.RefreshRequest(refreshToken)), tokens -> {
                if (tokens == null) {
                    session.clear();
                    showLogin("Сервер не восстановил сессию. Войдите снова.");
                    return;
                }
                session.saveTokens(tokens.accessToken, tokens.refreshToken);
                loadCurrentUser();
            }, error -> {
                session.clear();
                showLogin("Сессия истекла. Войдите снова. " + error);
            });
        } catch (SessionManager.SessionStorageException error) {
            showLogin(error.getMessage());
        }
    }

    void showLogin(String message) {
        authScreens.showLogin(message);
    }

    void showRegistration() {
        authScreens.showRegistration();
    }

    void loadCurrentUser() {
        execute(api.me(), user -> {
            if (user == null) {
                session.clear();
                showLogin("Не удалось получить профиль пользователя.");
                return;
            }
            currentUser = user;
            if (user.passwordChangeRequired) showPasswordChange(true);
            else showHome();
        });
    }

    void showHome() {
        dashboardScreens.showHome();
    }

    void showAnalytics() {
        dashboardScreens.showAnalytics();
    }

    void showItems(int pageNumber) {
        enrollmentListScreen.showItems(pageNumber);
    }

    Map<String, String> itemFilters() {
        return enrollmentListScreen.itemFilters();
    }

    void showEnrollment(String id) {
        enrollmentDetailScreens.showEnrollment(id);
    }

    void showEnrollmentForm(Models.Enrollment existing) {
        enrollmentDetailScreens.showEnrollmentForm(existing);
    }

    void showReferences() {
        adminScreens.showReferences();
    }

    void showUsers(int pageNumber) {
        adminScreens.showUsers(pageNumber);
    }

    void showAudit(int pageNumber, String query) {
        adminScreens.showAudit(pageNumber, query);
    }

    void showPasswordChange(boolean required) {
        authScreens.showPasswordChange(required);
    }

    void logout() {
        String refreshToken;
        try {
            refreshToken = session.refreshToken();
        } catch (SessionManager.SessionStorageException error) {
            session.clear();
            currentUser = null;
            showLogin(error.getMessage());
            return;
        }
        execute(api.logout(new Models.RefreshRequest(refreshToken)), ignored -> finishLogout(null),
                error -> finishLogout(error));
    }

    private void finishLogout(String error) {
        session.clear();
        currentUser = null;
        showLogin(error == null ? null : "Локальная сессия очищена. Не удалось подтвердить выход на сервере: " + error);
    }

    void exportCsv() {
        csvTransferScreen.exportCsv();
    }

    LinearLayout page(String title, Runnable back, boolean scroll) {
        root.removeAllViews();
        LinearLayout header = Ui.horizontal(this);
        if (back != null) {
            AppCompatButton backButton = Ui.button(this, "‹", back);
            backButton.setTextSize(23);
            backButton.setPadding(0, 0, 0, 0);
            LinearLayout.LayoutParams backParams = new LinearLayout.LayoutParams(
                    Ui.dp(this, 48), Ui.dp(this, 48));
            backParams.rightMargin = Ui.dp(this, 8);
            header.addView(backButton, backParams);
        }
        TextView heading = Ui.heading(this, title);
        heading.setTextSize(22);
        header.addView(heading, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        header.setPadding(0, 0, 0, Ui.dp(this, 6));
        root.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        View divider = new View(this);
        divider.setBackgroundColor(0xffe1e8ef);
        root.addView(divider, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 1)));
        body = new FrameLayout(this);
        root.addView(body, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        LinearLayout content = Ui.vertical(this);
        content.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 20));
        if (scroll) {
            ScrollView scrollView = new ScrollView(this);
            scrollView.setFillViewport(true);
            scrollView.addView(content);
            body.addView(scrollView, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        } else {
            body.addView(content, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        return content;
    }

    <T> void execute(Call<T> call, Consumer<T> success) {
        execute(call, success, this::showError);
    }

    <T> void execute(Call<T> call, Consumer<T> success, Consumer<String> failure) {
        call.enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<T> current, Response<T> response) {
                if (response.isSuccessful()) {
                    success.accept(response.body());
                } else {
                    failure.accept(errorMessage(response));
                }
            }

            @Override
            public void onFailure(Call<T> current, Throwable error) {
                failure.accept(error.getMessage() == null ? "Не удалось связаться с сервером." : error.getMessage());
            }
        });
    }

    private String errorMessage(Response<?> response) {
        String body = "";
        try {
            if (response.errorBody() != null) body = response.errorBody().string();
        } catch (IOException error) {
            return "Ошибка HTTP " + response.code() + ". Не удалось прочитать ответ сервера.";
        }
        try {
            Models.ApiError apiError = new Gson().fromJson(body, Models.ApiError.class);
            if (apiError != null && !EnrollmentPresentation.isBlank(apiError.message)) return apiError.message;
            if (apiError != null && !EnrollmentPresentation.isBlank(apiError.error)) return apiError.error;
        } catch (com.google.gson.JsonParseException ignored) {
            if (!EnrollmentPresentation.isBlank(body)) return body;
        }
        return "Ошибка HTTP " + response.code() + ": " + response.message();
    }

    void showError(String message) {
        if (isFinishing() || EnrollmentPresentation.isBlank(message)) return;
        new AlertDialog.Builder(this).setTitle("Не удалось выполнить операцию")
                .setMessage(message).setPositiveButton("OK", null).show();
    }

    void put(Map<String, String> values, String key, String value) {
        if (!EnrollmentPresentation.isBlank(value)) values.put(key, value);
    }

    String optional(EditText input) {
        String value = input.getText().toString().trim();
        return value.trim().isEmpty() ? null : value;
    }

    boolean canEdit() {
        return hasRole("EDITOR") || isAdmin();
    }

    boolean isAdmin() {
        return hasRole("ADMIN");
    }

    private boolean hasRole(String role) {
        return currentUser != null && currentUser.roles != null && currentUser.roles.contains(role);
    }

    String rolesText(Set<String> roles) {
        return roles == null || roles.isEmpty() ? "без роли" : String.join(", ", roles);
    }
}
