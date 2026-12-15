package ui;

import javafx.fxml.FXML;
import javafx.scene.control.TabPane;
import ui.auth.AuthController;
import ui.enrollment.EnrollmentController;
import ui.parent.ParentViewController;

public class MainViewController {
    @FXML private TabPane workspaceTabs;
    @FXML private AuthController authViewController;
    @FXML private EnrollmentController enrollmentViewController;
    @FXML private ParentViewController parentViewController;

    @FXML
    private void initialize() {
        workspaceTabs.setDisable(true);
        authViewController.setOnAuthenticated(this::onAuthenticated);
        authViewController.setOnLoggedOut(this::onLoggedOut);
    }

    private void onAuthenticated() {
        workspaceTabs.setDisable(false);
        enrollmentViewController.onAuthenticated();
        parentViewController.onAuthenticated();
    }

    private void onLoggedOut() {
        workspaceTabs.setDisable(true);
    }
}
