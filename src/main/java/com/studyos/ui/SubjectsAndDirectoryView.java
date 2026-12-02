package com.studyos.ui;

import com.studyos.bl.controller.AcademicController;
import com.studyos.bl.controller.SubjectChangeListener;
import com.studyos.bl.controller.WorkspaceController;
import com.studyos.bl.model.AcademicPerson;
import com.studyos.bl.model.Instructor;
import com.studyos.bl.model.Subject;
import com.studyos.bl.model.TeachingAssistant;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Spinner;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class SubjectsAndDirectoryView extends VBox implements SubjectChangeListener {
    public static final List<String> COLOR_PALETTE = List.of(
            "#7C4D33", "#4A6B4E", "#3B5B76", "#9A5B25", "#7A3E48", "#5B4B73", "#3F6A66"
    );

    private final AcademicController academicController;
    private final WorkspaceController workspaceController;
    private final NavigationRouter router;
    private final Runnable onTimerStateChanged;

    private final FlowPane subjectsFlow = new FlowPane(16, 16);
    private final TableView<AcademicPerson> contactsTable = new TableView<>();
    private Map<Integer, List<String>> taughtCoursesByPerson = new HashMap<>();

    public SubjectsAndDirectoryView(AcademicController academicController,
                                    WorkspaceController workspaceController,
                                    NavigationRouter router,
                                    Runnable onTimerStateChanged) {
        this.academicController = academicController;
        this.workspaceController = workspaceController;
        this.router = router;
        this.onTimerStateChanged = onTimerStateChanged;

        getStyleClass().add("page-container");

        TabPane tabs = new TabPane();
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        VBox.setVgrow(tabs, Priority.ALWAYS);

        Tab subjectsTab = new Tab("Academic Subjects", buildSubjectsPane());
        Tab contactsTab = new Tab("Instructors & TAs", buildContactsPane());
        tabs.getTabs().addAll(subjectsTab, contactsTab);

        getChildren().add(tabs);
        academicController.addSubjectChangeListener(this);
        refreshData();
    }

    private VBox buildSubjectsPane() {
        VBox box = new VBox(14);
        box.setPadding(new Insets(14, 0, 0, 0));

        HBox topBar = new HBox(12);
        topBar.setAlignment(Pos.CENTER_LEFT);
        Label heading = new Label("Enrolled Courses & Instructor Assignments");
        heading.getStyleClass().add("card-title");
        Label subHint = new Label("Click any course card to view instructor office hours, outline progress, and resources");
        subHint.getStyleClass().add("card-subtitle");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Button addSubjectBtn = new Button("+ Add Subject");
        addSubjectBtn.getStyleClass().add("btn-primary");
        addSubjectBtn.setOnAction(e -> openSubjectModal(null));
        topBar.getChildren().addAll(heading, subHint, spacer, addSubjectBtn);

        ScrollPane scroll = new ScrollPane(subjectsFlow);
        scroll.setFitToWidth(true);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        box.getChildren().addAll(topBar, scroll);
        return box;
    }

    private VBox buildContactsPane() {
        VBox box = new VBox(12);
        box.setPadding(new Insets(14, 0, 0, 0));

        HBox header = new HBox(12);
        header.setAlignment(Pos.CENTER_LEFT);
        Label title = new Label("Course Instructors & Teaching Assistants");
        title.getStyleClass().add("card-title");
        Label subHint = new Label("Click any row to view consultation details and copy email");
        subHint.getStyleClass().add("card-subtitle");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Button addContactBtn = new Button("+ Add Instructor / TA");
        addContactBtn.getStyleClass().add("btn-primary");
        addContactBtn.setOnAction(e -> openContactFormModal(null));

        header.getChildren().addAll(title, subHint, spacer, addContactBtn);

        TableColumn<AcademicPerson, String> nameCol = new TableColumn<>("Name");
        nameCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getName()));
        nameCol.setPrefWidth(165);

        TableColumn<AcademicPerson, String> roleCol = new TableColumn<>("Role / Designation");
        roleCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getRoleCategory()));
        roleCol.setPrefWidth(210);

        TableColumn<AcademicPerson, String> coursesCol = new TableColumn<>("Courses Taught / Assisted");
        coursesCol.setCellValueFactory(c -> new SimpleStringProperty(resolveCoursesSummary(c.getValue())));
        coursesCol.setPrefWidth(220);

        TableColumn<AcademicPerson, String> officeCol = new TableColumn<>("Office No.");
        officeCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getOfficeNumber()));
        officeCol.setPrefWidth(95);

        TableColumn<AcademicPerson, String> hoursCol = new TableColumn<>("Office Hours");
        hoursCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getOfficeHours()));
        hoursCol.setPrefWidth(185);

        TableColumn<AcademicPerson, String> emailCol = new TableColumn<>("Email");
        emailCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getEmail()));
        emailCol.setPrefWidth(185);

        TableColumn<AcademicPerson, Void> actionsCol = new TableColumn<>("Actions");
        actionsCol.setPrefWidth(135);
        actionsCol.setCellFactory(col -> new TableCell<>() {
            private final Button editBtn = new Button("Edit");
            private final Button delBtn = new Button("Delete");
            private final HBox bar = new HBox(6, editBtn, delBtn);

            {
                bar.setAlignment(Pos.CENTER);
                editBtn.getStyleClass().add("btn-secondary");
                delBtn.getStyleClass().add("btn-danger");
                editBtn.addEventFilter(MouseEvent.MOUSE_CLICKED, MouseEvent::consume);
                delBtn.addEventFilter(MouseEvent.MOUSE_CLICKED, MouseEvent::consume);
                editBtn.setOnAction(e -> {
                    AcademicPerson item = getTableView().getItems().get(getIndex());
                    openContactFormModal(item);
                });
                delBtn.setOnAction(e -> {
                    AcademicPerson item = getTableView().getItems().get(getIndex());
                    academicController.deleteAcademicContact(item.getPersonId());
                });
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty ? null : bar);
            }
        });

        contactsTable.getColumns().addAll(List.of(nameCol, roleCol, coursesCol, officeCol, hoursCol, emailCol, actionsCol));
        contactsTable.setRowFactory(tv -> {
            TableRow<AcademicPerson> row = new TableRow<>();
            row.setOnMouseClicked(ev -> {
                if (!row.isEmpty() && row.getItem() != null) {
                    openContactDetailModal(row.getItem());
                }
            });
            return row;
        });
        VBox.setVgrow(contactsTable, Priority.ALWAYS);

        box.getChildren().addAll(header, contactsTable);
        return box;
    }

    private String resolveCoursesSummary(AcademicPerson person) {
        List<String> taught = taughtCoursesByPerson.get(person.getPersonId());
        if (taught != null && !taught.isEmpty()) {
            return String.join(", ", taught);
        }
        if (person instanceof TeachingAssistant ta && ta.getAssignedLab() != null && !ta.getAssignedLab().isBlank()) {
            return ta.getAssignedLab();
        }
        return "—";
    }

    public void refreshData() {
        List<AcademicPerson> contacts = academicController.getAllAcademicContacts();
        Map<Integer, AcademicPerson> personById = new HashMap<>();
        for (AcademicPerson p : contacts) {
            personById.put(p.getPersonId(), p);
        }

        List<Subject> subjects = academicController.getAllSubjects();
        Map<Integer, List<String>> courseMap = new HashMap<>();
        for (Subject s : subjects) {
            if (s.getInstructorId() != null) {
                courseMap.computeIfAbsent(s.getInstructorId(), k -> new ArrayList<>())
                        .add(s.getCourseCode() + " (" + s.getTitle() + ")");
            }
        }
        this.taughtCoursesByPerson = courseMap;

        subjectsFlow.getChildren().clear();

        for (Subject subject : subjects) {
            VBox card = new VBox(10);
            card.getStyleClass().add("card-interactive");
            card.setPrefWidth(340);
            card.setStyle("-fx-border-width: 1 1 1 6; -fx-border-color: #DFD3C3 #DFD3C3 #DFD3C3 " + subject.getColorBadge() + ";");

            HBox badgeRow = new HBox(8);
            badgeRow.setAlignment(Pos.CENTER_LEFT);
            Label codeBadge = new Label(subject.getCourseCode());
            codeBadge.getStyleClass().add("subject-pill");
            codeBadge.setStyle("-fx-background-color: " + subject.getColorBadge() + ";");
            Label credits = new Label(subject.getCreditHours() + " Credit Hours");
            credits.getStyleClass().add("card-subtitle");
            badgeRow.getChildren().addAll(codeBadge, credits);

            Label titleLbl = new Label(subject.getTitle());
            titleLbl.getStyleClass().add("item-heading");
            titleLbl.setWrapText(true);

            AcademicPerson instructor = subject.getInstructorId() != null ? personById.get(subject.getInstructorId()) : null;
            Label instrLbl = new Label(instructor != null
                    ? instructor.getName() + " • " + instructor.getOfficeNumber() + " (" + instructor.getOfficeHours() + ")"
                    : "Instructor: Unassigned");
            instrLbl.getStyleClass().add("card-subtitle");
            instrLbl.setWrapText(true);

            ProgressBar pb = new ProgressBar(subject.calculateOutlineProgressFraction());
            pb.setMaxWidth(Double.MAX_VALUE);
            Label statsLbl = new Label(String.format("Outline: %.0f%% • %d Exams • %d Resources",
                    subject.calculateOutlineProgress(), subject.getExams().size(), subject.getResources().size()));
            statsLbl.getStyleClass().add("card-subtitle");

            HBox actions = new HBox(8);
            actions.setAlignment(Pos.CENTER_RIGHT);
            Button editBtn = new Button("Edit");
            editBtn.getStyleClass().add("btn-secondary");
            editBtn.addEventFilter(MouseEvent.MOUSE_CLICKED, MouseEvent::consume);
            editBtn.setOnAction(e -> openSubjectModal(subject));

            Button delBtn = new Button("Delete");
            delBtn.getStyleClass().add("btn-danger");
            delBtn.addEventFilter(MouseEvent.MOUSE_CLICKED, MouseEvent::consume);
            delBtn.setOnAction(e -> confirmAndDeleteSubject(subject));
            actions.getChildren().addAll(editBtn, delBtn);

            card.getChildren().addAll(badgeRow, titleLbl, instrLbl, pb, statsLbl, actions);
            card.setOnMouseClicked(e -> SubjectDetailModal.show(
                    getScene() != null ? getScene().getWindow() : null,
                    subject,
                    academicController,
                    workspaceController,
                    router,
                    onTimerStateChanged
            ));
            subjectsFlow.getChildren().add(card);
        }

        contactsTable.getItems().setAll(contacts);
    }

    private void confirmAndDeleteSubject(Subject subject) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Confirm Subject Deletion");
        confirm.setHeaderText("Delete " + subject.getCourseCode() + " — " + subject.getTitle() + "?");
        confirm.setContentText("Deleting this subject will remove its linked tasks, syllabus topics, exams, and resources, and unlink associated workspaces. Continue?");
        if (getScene() != null) {
            confirm.initOwner(getScene().getWindow());
            if (confirm.getDialogPane().getScene() != null) {
                GoogleOAuthDialog.applyStylesheet(confirm.getDialogPane().getScene());
            }
        }
        if (confirm.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK) {
            academicController.deleteSubject(subject.getSubjectId());
        }
    }

    private void openContactDetailModal(AcademicPerson person) {
        Stage modal = new Stage();
        modal.initModality(Modality.WINDOW_MODAL);
        if (getScene() != null) {
            modal.initOwner(getScene().getWindow());
        }
        modal.setTitle(person.getName() + " — Contact Card");

        VBox root = new VBox(12);
        root.setPadding(new Insets(20));
        root.getStyleClass().add("card");

        Label roleBadge = new Label(person instanceof TeachingAssistant ? "TEACHING ASSISTANT" : "FACULTY INSTRUCTOR");
        roleBadge.getStyleClass().add(person instanceof TeachingAssistant ? "badge-purple" : "badge-neutral");

        Label heading = new Label(person.getName());
        heading.getStyleClass().add("modal-title");

        Label locLbl = new Label(person.getLocationSummary());
        locLbl.getStyleClass().add("section-label-bold");

        Label coursesLbl = new Label("Courses / Labs: " + resolveCoursesSummary(person));
        coursesLbl.getStyleClass().add("card-subtitle");
        coursesLbl.setWrapText(true);

        TextArea cardArea = new TextArea(person.getContactCardText());
        cardArea.setEditable(false);
        cardArea.setWrapText(true);
        cardArea.setPrefRowCount(5);

        Label copiedFeedback = new Label();
        copiedFeedback.getStyleClass().add("validation-success");

        HBox footer = new HBox(10);
        footer.setAlignment(Pos.CENTER_RIGHT);

        Button copyEmailBtn = new Button("Copy Email (" + person.getEmail() + ")");
        copyEmailBtn.getStyleClass().add("btn-secondary");
        copyEmailBtn.setOnAction(e -> {
            ClipboardContent content = new ClipboardContent();
            content.putString(person.getEmail());
            Clipboard.getSystemClipboard().setContent(content);
            copiedFeedback.setText("Copied to clipboard!");
        });

        Button editBtn = new Button("Edit");
        editBtn.getStyleClass().add("btn-secondary");
        editBtn.setOnAction(e -> {
            modal.close();
            openContactFormModal(person);
        });

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Button closeBtn = new Button("Close");
        closeBtn.getStyleClass().add("btn-primary");
        closeBtn.setOnAction(e -> modal.close());

        footer.getChildren().addAll(copyEmailBtn, editBtn, copiedFeedback, spacer, closeBtn);
        root.getChildren().addAll(roleBadge, heading, locLbl, coursesLbl, cardArea, footer);

        Scene scene = new Scene(root, 540, 390);
        GoogleOAuthDialog.applyStylesheet(scene);
        modal.setScene(scene);
        modal.showAndWait();
    }

    public void openSubjectModal(Subject editing) {
        Stage modal = new Stage();
        modal.initModality(Modality.WINDOW_MODAL);
        if (getScene() != null) {
            modal.initOwner(getScene().getWindow());
        }
        modal.setTitle(editing == null ? "Add Academic Subject" : "Edit Subject — " + editing.getCourseCode());

        VBox root = new VBox(12);
        root.setPadding(new Insets(20));
        root.getStyleClass().add("card");

        TextField codeField = new TextField(editing != null ? editing.getCourseCode() : "");
        codeField.setPromptText("e.g., CS-4001");

        TextField titleField = new TextField(editing != null ? editing.getTitle() : "");
        titleField.setPromptText("e.g., Artificial Intelligence");

        Spinner<Integer> creditsSpinner = new Spinner<>(1, 6, editing != null ? editing.getCreditHours() : 3);
        creditsSpinner.setMaxWidth(Double.MAX_VALUE);

        ComboBox<String> colorCombo = new ComboBox<>();
        colorCombo.getItems().addAll(COLOR_PALETTE);
        colorCombo.setValue(editing != null && COLOR_PALETTE.contains(editing.getColorBadge())
                ? editing.getColorBadge()
                : (editing != null ? editing.getColorBadge() : COLOR_PALETTE.get(0)));
        colorCombo.setMaxWidth(Double.MAX_VALUE);

        ComboBox<AcademicPerson> instructorCombo = new ComboBox<>();
        List<AcademicPerson> instructors = academicController.getAllAcademicContacts().stream()
                .filter(p -> p instanceof Instructor)
                .toList();
        instructorCombo.getItems().addAll(instructors);
        instructorCombo.setMaxWidth(Double.MAX_VALUE);
        if (editing != null && editing.getInstructorId() != null) {
            instructors.stream()
                    .filter(inst -> inst.getPersonId() == editing.getInstructorId())
                    .findFirst()
                    .ifPresent(instructorCombo::setValue);
        } else if (!instructors.isEmpty()) {
            instructorCombo.getSelectionModel().selectFirst();
        }

        Label errorLabel = new Label();
        errorLabel.getStyleClass().add("validation-error");
        errorLabel.setVisible(false);
        errorLabel.setManaged(false);

        codeField.textProperty().addListener((obs, o, n) -> {
            codeField.getStyleClass().remove("input-invalid");
            errorLabel.setVisible(false);
            errorLabel.setManaged(false);
        });
        titleField.textProperty().addListener((obs, o, n) -> {
            titleField.getStyleClass().remove("input-invalid");
            errorLabel.setVisible(false);
            errorLabel.setManaged(false);
        });

        HBox footer = new HBox(10);
        footer.setAlignment(Pos.CENTER_RIGHT);
        Button cancelBtn = new Button("Cancel");
        cancelBtn.getStyleClass().add("btn-secondary");
        cancelBtn.setOnAction(e -> modal.close());

        Button saveBtn = new Button(editing == null ? "Create Subject" : "Save Changes");
        saveBtn.getStyleClass().add("btn-primary");
        saveBtn.setOnAction(e -> {
            String code = codeField.getText() != null ? codeField.getText().trim() : "";
            String title = titleField.getText() != null ? titleField.getText().trim() : "";
            if (code.isBlank()) {
                codeField.getStyleClass().add("input-invalid");
                showError(errorLabel, "Course code is required.");
                return;
            }
            if (!academicController.isCourseCodeAvailable(code, editing != null ? editing.getSubjectId() : null)) {
                codeField.getStyleClass().add("input-invalid");
                showError(errorLabel, "Course code '" + code.toUpperCase() + "' already exists. Choose a unique code.");
                return;
            }
            if (title.isBlank()) {
                titleField.getStyleClass().add("input-invalid");
                showError(errorLabel, "Subject title cannot be blank.");
                return;
            }
            AcademicPerson selInst = instructorCombo.getValue();
            Integer instructorId = selInst != null ? selInst.getPersonId() : null;
            try {
                if (editing == null) {
                    academicController.createSubject(code, title, creditsSpinner.getValue(), colorCombo.getValue(), instructorId);
                } else {
                    academicController.updateSubject(editing, code, title, creditsSpinner.getValue(), colorCombo.getValue(), instructorId);
                }
                modal.close();
            } catch (IllegalArgumentException ex) {
                showError(errorLabel, ex.getMessage());
            }
        });
        footer.getChildren().addAll(cancelBtn, saveBtn);

        root.getChildren().addAll(
                new Label("Course Code (Unique):"), codeField,
                new Label("Course Title:"), titleField,
                new Label("Credit Hours (1–6):"), creditsSpinner,
                new Label("Ink Accent Color:"), colorCombo,
                new Label("Assigned Instructor:"), instructorCombo,
                errorLabel, footer
        );

        Scene scene = new Scene(root, 440, 465);
        GoogleOAuthDialog.applyStylesheet(scene);
        modal.setScene(scene);
        modal.showAndWait();
    }

    private void openContactFormModal(AcademicPerson editing) {
        Stage modal = new Stage();
        modal.initModality(Modality.WINDOW_MODAL);
        if (getScene() != null) {
            modal.initOwner(getScene().getWindow());
        }
        modal.setTitle(editing == null ? "Add Instructor or TA" : "Edit Contact — " + editing.getName());

        VBox root = new VBox(10);
        root.setPadding(new Insets(18));
        root.getStyleClass().add("card");

        boolean isEditingTa = editing instanceof TeachingAssistant;
        ComboBox<String> roleCombo = new ComboBox<>();
        roleCombo.getItems().addAll("Instructor", "Teaching Assistant");
        roleCombo.setValue(isEditingTa ? "Teaching Assistant" : "Instructor");
        roleCombo.setMaxWidth(Double.MAX_VALUE);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(8);

        TextField nameField = new TextField(editing != null ? editing.getName() : "");
        nameField.setPromptText("Dr. / Mr. / Ms. Full Name");
        GridPane.setHgrow(nameField, Priority.ALWAYS);

        TextField emailField = new TextField(editing != null ? editing.getEmail() : "");
        emailField.setPromptText("firstname.lastname@nu.edu.pk");

        TextField deptField = new TextField(editing != null && editing.getDepartment() != null
                ? editing.getDepartment()
                : "Computer Science");

        TextField officeField = new TextField(editing != null ? editing.getOfficeNumber() : "");
        officeField.setPromptText("e.g., C-102 or D-503");

        TextField hoursField = new TextField(editing != null ? editing.getOfficeHours() : "");
        hoursField.setPromptText("e.g., Mon & Wed 11:30–13:00");

        String initialDetail = "";
        if (editing instanceof Instructor inst) {
            initialDetail = inst.getDesignation();
        } else if (editing instanceof TeachingAssistant ta) {
            initialDetail = ta.getAssignedLab();
        }
        TextField detailField = new TextField(initialDetail != null ? initialDetail : "");
        Label detailLbl = new Label();

        Runnable syncRoleField = () -> {
            if ("Instructor".equals(roleCombo.getValue())) {
                detailLbl.setText("Designation:");
                detailField.setPromptText("Professor / Associate Professor / Lecturer");
            } else {
                detailLbl.setText("Assigned Lab / Course:");
                detailField.setPromptText("CS-3004 — Software Design Lab");
            }
        };
        syncRoleField.run();
        roleCombo.setOnAction(e -> syncRoleField.run());

        grid.add(new Label("Full Name:"), 0, 0);
        grid.add(nameField, 1, 0);
        grid.add(new Label("Email (@nu.edu.pk):"), 0, 1);
        grid.add(emailField, 1, 1);
        grid.add(new Label("Department:"), 0, 2);
        grid.add(deptField, 1, 2);
        grid.add(new Label("Office / Room No.:"), 0, 3);
        grid.add(officeField, 1, 3);
        grid.add(new Label("Office Hours:"), 0, 4);
        grid.add(hoursField, 1, 4);
        grid.add(detailLbl, 0, 5);
        grid.add(detailField, 1, 5);

        Label errLbl = new Label();
        errLbl.getStyleClass().add("validation-error");
        errLbl.setVisible(false);
        errLbl.setManaged(false);

        List.of(nameField, emailField, officeField, hoursField).forEach(tf ->
                tf.textProperty().addListener((obs, o, n) -> {
                    tf.getStyleClass().remove("input-invalid");
                    errLbl.setVisible(false);
                    errLbl.setManaged(false);
                }));

        HBox footer = new HBox(10);
        footer.setAlignment(Pos.CENTER_RIGHT);

        if (editing != null) {
            Button delBtn = new Button("Delete");
            delBtn.getStyleClass().add("btn-danger");
            delBtn.setOnAction(e -> {
                academicController.deleteAcademicContact(editing.getPersonId());
                modal.close();
            });
            Region sp = new Region();
            HBox.setHgrow(sp, Priority.ALWAYS);
            footer.getChildren().addAll(delBtn, sp);
        }

        Button cancel = new Button("Cancel");
        cancel.getStyleClass().add("btn-secondary");
        cancel.setOnAction(e -> modal.close());

        Button save = new Button(editing == null ? "Add Contact" : "Save Changes");
        save.getStyleClass().add("btn-primary");
        save.setOnAction(e -> {
            if (nameField.getText() == null || nameField.getText().isBlank()) {
                nameField.getStyleClass().add("input-invalid");
                showError(errLbl, "Name cannot be blank.");
                return;
            }
            if (emailField.getText() == null || emailField.getText().isBlank() || !emailField.getText().contains("@")) {
                emailField.getStyleClass().add("input-invalid");
                showError(errLbl, "Enter a valid academic email address containing '@'.");
                return;
            }
            if (officeField.getText() == null || officeField.getText().isBlank()) {
                officeField.getStyleClass().add("input-invalid");
                showError(errLbl, "Office or room number is required (e.g., C-102).");
                return;
            }
            if (hoursField.getText() == null || hoursField.getText().isBlank()) {
                hoursField.getStyleClass().add("input-invalid");
                showError(errLbl, "Office or help-desk hours are required.");
                return;
            }

            int existingId = editing != null ? editing.getPersonId() : 0;
            String detailVal = detailField.getText() != null && !detailField.getText().isBlank()
                    ? detailField.getText().trim()
                    : ("Instructor".equals(roleCombo.getValue()) ? "Lecturer" : "Computing Lab");

            AcademicPerson toSave = "Teaching Assistant".equals(roleCombo.getValue())
                    ? new TeachingAssistant(existingId, nameField.getText(), emailField.getText(),
                    deptField.getText(), officeField.getText(), hoursField.getText(), detailVal)
                    : new Instructor(existingId, nameField.getText(), emailField.getText(),
                    deptField.getText(), officeField.getText(), hoursField.getText(), detailVal);

            try {
                academicController.saveAcademicContact(toSave);
                modal.close();
            } catch (IllegalArgumentException ex) {
                showError(errLbl, ex.getMessage());
            }
        });
        footer.getChildren().addAll(cancel, save);

        root.getChildren().addAll(new Label("Academic Role:"), roleCombo, grid, errLbl, footer);
        Scene scene = new Scene(root, 450, 410);
        GoogleOAuthDialog.applyStylesheet(scene);
        modal.setScene(scene);
        modal.showAndWait();
    }

    private void showError(Label label, String msg) {
        label.setText(msg);
        label.setVisible(true);
        label.setManaged(true);
    }

    @Override
    public void onAcademicDataChanged() {
        refreshData();
    }
}
