package com.studyos.ui;

import com.studyos.bl.controller.AcademicController;
import com.studyos.bl.controller.SubjectChangeListener;
import com.studyos.bl.model.AcademicCalendar;
import com.studyos.bl.model.CalendarEntry;
import com.studyos.bl.model.CalendarEntryType;
import com.studyos.bl.model.CalendarViewMode;
import com.studyos.bl.model.ClassroomAssignment;
import com.studyos.bl.model.Subject;
import com.studyos.bl.model.SubjectResource;
import com.studyos.bl.model.TaskPriority;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.control.TextField;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public class AcademicCalendarView extends VBox implements SubjectChangeListener {
    private static final DateTimeFormatter MONTH_FMT = DateTimeFormatter.ofPattern("MMMM yyyy");
    private static final DateTimeFormatter DETAIL_FMT = DateTimeFormatter.ofPattern("EEE, MMM dd yyyy HH:mm");
    private static final DateTimeFormatter DAY_HEADER_FMT = DateTimeFormatter.ofPattern("EEEE, MMMM dd, yyyy");
    private static final List<String> WEEKDAYS = List.of("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun");

    private final AcademicController academicController;

    private YearMonth activeMonth = YearMonth.now();
    private LocalDate agendaAnchorDate = LocalDate.now();
    private CalendarViewMode currentMode = CalendarViewMode.MONTHLY;

    private final Label periodLabel = new Label();
    private final Label offlineIndicatorLabel = new Label("Offline: Showing cached calendar");
    private AcademicCalendar lastCachedCalendar;
    private List<Subject> lastCachedSubjects = List.of();
    private final FlowPane subjectFilterBar = new FlowPane(12, 6);
    private final Set<Integer> enabledSubjectIds = new HashSet<>();
    private boolean includeGeneralItems = true;
    private boolean initializedFilters;

    private final StackPane calendarBodyHolder = new StackPane();

    public AcademicCalendarView(AcademicController academicController) {
        this.academicController = academicController;
        getStyleClass().add("page-container");

        VBox headerCard = new VBox(10);
        headerCard.getStyleClass().add("card");

        HBox navRow = new HBox(10);
        navRow.setAlignment(Pos.CENTER_LEFT);

        Button prevBtn = new Button("◀ Prev");
        prevBtn.getStyleClass().add("btn-secondary");
        prevBtn.setOnAction(e -> {
            if (currentMode == CalendarViewMode.MONTHLY) {
                activeMonth = activeMonth.minusMonths(1);
            } else {
                agendaAnchorDate = agendaAnchorDate.minusWeeks(1);
                activeMonth = YearMonth.from(agendaAnchorDate);
            }
            renderCalendar();
        });

        Button todayBtn = new Button("Today");
        todayBtn.getStyleClass().add("btn-secondary");
        todayBtn.setOnAction(e -> {
            activeMonth = YearMonth.now();
            agendaAnchorDate = LocalDate.now();
            renderCalendar();
        });

        Button nextBtn = new Button("Next ▶");
        nextBtn.getStyleClass().add("btn-secondary");
        nextBtn.setOnAction(e -> {
            if (currentMode == CalendarViewMode.MONTHLY) {
                activeMonth = activeMonth.plusMonths(1);
            } else {
                agendaAnchorDate = agendaAnchorDate.plusWeeks(1);
                activeMonth = YearMonth.from(agendaAnchorDate);
            }
            renderCalendar();
        });

        periodLabel.getStyleClass().add("period-title");
        offlineIndicatorLabel.getStyleClass().add("badge-orange");
        offlineIndicatorLabel.setVisible(false);
        offlineIndicatorLabel.setManaged(false);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Button monthModeBtn = new Button("Monthly Grid");
        monthModeBtn.getStyleClass().add("btn-primary");
        Button weekModeBtn = new Button("Weekly Agenda");
        weekModeBtn.getStyleClass().add("btn-secondary");

        monthModeBtn.setOnAction(e -> {
            currentMode = CalendarViewMode.MONTHLY;
            monthModeBtn.getStyleClass().setAll("btn-primary");
            weekModeBtn.getStyleClass().setAll("btn-secondary");
            renderCalendar();
        });
        weekModeBtn.setOnAction(e -> {
            currentMode = CalendarViewMode.WEEKLY_AGENDA;
            weekModeBtn.getStyleClass().setAll("btn-primary");
            monthModeBtn.getStyleClass().setAll("btn-secondary");
            renderCalendar();
        });

        navRow.getChildren().addAll(prevBtn, todayBtn, nextBtn, periodLabel, offlineIndicatorLabel, spacer, monthModeBtn, weekModeBtn);
        headerCard.getChildren().addAll(navRow, subjectFilterBar);

        VBox contentCard = new VBox();
        contentCard.getStyleClass().add("card");
        VBox.setVgrow(contentCard, Priority.ALWAYS);
        VBox.setVgrow(calendarBodyHolder, Priority.ALWAYS);
        contentCard.getChildren().add(calendarBodyHolder);

        getChildren().addAll(headerCard, contentCard);
        academicController.addSubjectChangeListener(this);
        rebuildSubjectFilters();
        renderCalendar();
    }

    public void focusOnDate(LocalDate date) {
        if (date != null) {
            this.agendaAnchorDate = date;
            this.activeMonth = YearMonth.from(date);
            renderCalendar();
        }
    }

    private void rebuildSubjectFilters() {
        List<Subject> subjects;
        try {
            subjects = academicController.getAllSubjects();
            lastCachedSubjects = subjects;
        } catch (RuntimeException ex) {
            subjects = lastCachedSubjects;
        }
        if (!initializedFilters) {
            for (Subject s : subjects) {
                enabledSubjectIds.add(s.getSubjectId());
            }
            initializedFilters = true;
        } else {
            for (Subject s : subjects) {
                if (!enabledSubjectIds.contains(s.getSubjectId())) {
                    enabledSubjectIds.add(s.getSubjectId());
                }
            }
        }

        subjectFilterBar.getChildren().clear();
        Label filterTitle = new Label("Filter by Subject:");
        filterTitle.getStyleClass().add("section-label-bold");
        subjectFilterBar.getChildren().add(filterTitle);

        for (Subject s : subjects) {
            CheckBox cb = new CheckBox(s.getCourseCode());
            cb.setSelected(enabledSubjectIds.contains(s.getSubjectId()));
            cb.setStyle("-fx-font-weight: bold; -fx-text-fill: " + s.getColorBadge() + ";");
            cb.setOnAction(e -> {
                if (cb.isSelected()) {
                    enabledSubjectIds.add(s.getSubjectId());
                } else {
                    enabledSubjectIds.remove(s.getSubjectId());
                }
                renderCalendar();
            });
            subjectFilterBar.getChildren().add(cb);
        }

        CheckBox generalCb = new CheckBox("General / Unassigned");
        generalCb.setSelected(includeGeneralItems);
        generalCb.setOnAction(e -> {
            includeGeneralItems = generalCb.isSelected();
            renderCalendar();
        });
        subjectFilterBar.getChildren().add(generalCb);
    }

    public void renderCalendar() {
        List<Subject> subjects;
        try {
            subjects = academicController.getAllSubjects();
            lastCachedSubjects = subjects;
        } catch (RuntimeException ex) {
            subjects = lastCachedSubjects;
        }
        Map<Integer, Subject> subMap = new HashMap<>();
        for (Subject s : subjects) {
            subMap.put(s.getSubjectId(), s);
        }

        AcademicCalendar calendar;
        try {
            calendar = academicController.getAcademicCalendar(activeMonth);
            lastCachedCalendar = calendar;
            offlineIndicatorLabel.setVisible(false);
            offlineIndicatorLabel.setManaged(false);
        } catch (RuntimeException ex) {
            calendar = lastCachedCalendar != null
                    ? lastCachedCalendar
                    : new AcademicCalendar(1, activeMonth, currentMode);
            offlineIndicatorLabel.setVisible(true);
            offlineIndicatorLabel.setManaged(true);
        }
        calendar.setViewMode(currentMode);

        List<CalendarEntry> subjectFiltered = calendar.filterBySubjects(enabledSubjectIds, includeGeneralItems);

        calendarBodyHolder.getChildren().clear();
        if (currentMode == CalendarViewMode.MONTHLY) {
            periodLabel.setText(activeMonth.format(MONTH_FMT));
            calendarBodyHolder.getChildren().add(buildMonthlyGrid(subjectFiltered, subMap));
        } else {
            List<CalendarEntry> weekly = calendar.getChronologicalSchedule(agendaAnchorDate, CalendarViewMode.WEEKLY_AGENDA)
                    .stream()
                    .filter(subjectFiltered::contains)
                    .collect(Collectors.toList());
            LocalDate monday = agendaAnchorDate.with(java.time.temporal.TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            periodLabel.setText("Week of " + monday + " to " + monday.plusDays(6));
            calendarBodyHolder.getChildren().add(buildWeeklyAgenda(weekly, subMap));
        }
    }

    private ScrollPane buildMonthlyGrid(List<CalendarEntry> entries, Map<Integer, Subject> subMap) {
        GridPane grid = new GridPane();
        grid.setHgap(6);
        grid.setVgap(6);

        for (int c = 0; c < 7; c++) {
            ColumnConstraints cc = new ColumnConstraints();
            cc.setPercentWidth(100.0 / 7.0);
            grid.getColumnConstraints().add(cc);

            Label dayHeader = new Label(WEEKDAYS.get(c));
            dayHeader.getStyleClass().add("calendar-weekday-header");
            grid.add(dayHeader, c, 0);
        }

        Map<LocalDate, List<CalendarEntry>> byDate = entries.stream()
                .filter(e -> e.getDate() != null && YearMonth.from(e.getDate()).equals(activeMonth))
                .collect(Collectors.groupingBy(CalendarEntry::getDate));

        LocalDate firstOfMonth = activeMonth.atDay(1);
        int startCol = firstOfMonth.getDayOfWeek().getValue() - 1;
        int daysInMonth = activeMonth.lengthOfMonth();
        LocalDate today = LocalDate.now();

        int row = 1;
        int col = startCol;
        for (int day = 1; day <= daysInMonth; day++) {
            LocalDate cellDate = activeMonth.atDay(day);
            VBox cell = new VBox(4);
            cell.setMinHeight(94);
            cell.getStyleClass().add(cellDate.equals(today) ? "calendar-cell-today" : "calendar-cell");

            Label dayNum = new Label(String.valueOf(day));
            dayNum.getStyleClass().add(cellDate.equals(today) ? "calendar-day-today" : "calendar-day-number");
            cell.getChildren().add(dayNum);

            List<CalendarEntry> dayItems = byDate.getOrDefault(cellDate, List.of());
            for (CalendarEntry item : dayItems) {
                Label chip = createEntryChip(item, subMap);
                cell.getChildren().add(chip);
            }

            cell.setOnMouseClicked(e -> showDayAgendaPopup(cellDate, dayItems, subMap));

            grid.add(cell, col, row);
            col++;
            if (col > 6) {
                col = 0;
                row++;
            }
        }

        ScrollPane scroll = new ScrollPane(grid);
        scroll.setFitToWidth(true);
        return scroll;
    }

    private ScrollPane buildWeeklyAgenda(List<CalendarEntry> weeklyEntries, Map<Integer, Subject> subMap) {
        VBox list = new VBox(10);
        list.setPadding(new Insets(6));

        if (weeklyEntries.isEmpty()) {
            Label empty = new Label("No scheduled tasks, Classroom assignments, or exams in this 7-day window.");
            empty.getStyleClass().add("card-subtitle");
            list.getChildren().add(empty);
        } else {
            for (CalendarEntry item : weeklyEntries) {
                HBox row = new HBox(12);
                row.setAlignment(Pos.CENTER_LEFT);
                row.getStyleClass().add("row-item-interactive");

                Label typeBadge = new Label(switch (item.getSourceType()) {
                    case EXAM -> "EXAM";
                    case CLASSROOM_ASSIGNMENT -> "CLASSROOM";
                    case STUDY_TASK -> "TASK";
                });
                typeBadge.getStyleClass().add(switch (item.getSourceType()) {
                    case EXAM -> "badge-red";
                    case CLASSROOM_ASSIGNMENT -> "badge-purple";
                    case STUDY_TASK -> "badge-blue";
                });

                VBox details = new VBox(3);
                Label title = new Label(item.getTitle());
                title.getStyleClass().add("section-label-bold");
                Label timeAndSub = new Label(item.getDateTime().format(DETAIL_FMT)
                        + (item.getSubjectId() != null && subMap.containsKey(item.getSubjectId())
                        ? " • " + subMap.get(item.getSubjectId()).getCourseCode()
                        : ""));
                timeAndSub.getStyleClass().add("card-subtitle");
                details.getChildren().addAll(title, timeAndSub);

                Region sp = new Region();
                HBox.setHgrow(sp, Priority.ALWAYS);

                Button inspectBtn = new Button("Details");
                inspectBtn.getStyleClass().add("btn-secondary");
                inspectBtn.addEventFilter(MouseEvent.MOUSE_CLICKED, MouseEvent::consume);
                inspectBtn.setOnAction(e -> showEntryDetailPopup(item, subMap));

                row.getChildren().addAll(typeBadge, details, sp, inspectBtn);
                row.setOnMouseClicked(e -> showEntryDetailPopup(item, subMap));
                list.getChildren().add(row);
            }
        }

        ScrollPane sp = new ScrollPane(list);
        sp.setFitToWidth(true);
        return sp;
    }

    private Label createEntryChip(CalendarEntry item, Map<Integer, Subject> subMap) {
        String prefix = switch (item.getSourceType()) {
            case EXAM -> "[Exam] ";
            case CLASSROOM_ASSIGNMENT -> "[GCR] ";
            case STUDY_TASK -> "[Task] ";
        };
        Label chip = new Label(prefix + item.getTitle());
        chip.getStyleClass().add("calendar-chip");
        chip.setMaxWidth(Double.MAX_VALUE);

        String variant = switch (item.getSourceType()) {
            case EXAM -> "calendar-chip-exam";
            case CLASSROOM_ASSIGNMENT -> "calendar-chip-gcr";
            case STUDY_TASK -> (item.getSubjectId() != null && subMap.containsKey(item.getSubjectId()))
                    ? "calendar-chip-task"
                    : "calendar-chip-general";
        };
        chip.getStyleClass().add(variant);
        chip.addEventFilter(MouseEvent.MOUSE_CLICKED, e -> {
            e.consume();
            showEntryDetailPopup(item, subMap);
        });
        return chip;
    }

    private void showDayAgendaPopup(LocalDate date, List<CalendarEntry> initialItems, Map<Integer, Subject> subMap) {
        Stage popup = new Stage();
        popup.initModality(Modality.WINDOW_MODAL);
        if (getScene() != null) {
            popup.initOwner(getScene().getWindow());
        }
        popup.setTitle("Day Agenda — " + date);

        VBox root = new VBox(12);
        root.setPadding(new Insets(20));
        root.getStyleClass().add("card");

        Label title = new Label(date.format(DAY_HEADER_FMT));
        title.getStyleClass().add("modal-title");

        VBox itemsBox = new VBox(8);
        if (initialItems.isEmpty()) {
            Label empty = new Label("No tasks, exams, or Classroom items scheduled for this date.");
            empty.getStyleClass().add("card-subtitle");
            itemsBox.getChildren().add(empty);
        } else {
            for (CalendarEntry item : initialItems) {
                HBox row = new HBox(10);
                row.setAlignment(Pos.CENTER_LEFT);
                row.getStyleClass().add("row-item-interactive");

                Label tag = new Label(switch (item.getSourceType()) {
                    case EXAM -> "EXAM";
                    case CLASSROOM_ASSIGNMENT -> "CLASSROOM";
                    case STUDY_TASK -> "TASK";
                });
                tag.getStyleClass().add(switch (item.getSourceType()) {
                    case EXAM -> "badge-red";
                    case CLASSROOM_ASSIGNMENT -> "badge-purple";
                    case STUDY_TASK -> "badge-blue";
                });

                Label itemTitle = new Label(item.getTitle());
                itemTitle.getStyleClass().add("section-label-bold");
                Region sp = new Region();
                HBox.setHgrow(sp, Priority.ALWAYS);
                row.getChildren().addAll(tag, itemTitle, sp);
                row.setOnMouseClicked(ev -> {
                    popup.close();
                    showEntryDetailPopup(item, subMap);
                });
                itemsBox.getChildren().add(row);
            }
        }

        ScrollPane scroll = new ScrollPane(itemsBox);
        scroll.setFitToWidth(true);
        scroll.setPrefHeight(170);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        Label quickAddHeader = new Label("+ Quick Add Task for This Date:");
        quickAddHeader.getStyleClass().add("section-label-bold");

        TextField newTaskField = new TextField();
        newTaskField.setPromptText("Task title due on " + date + "...");
        HBox.setHgrow(newTaskField, Priority.ALWAYS);

        ComboBox<Subject> subCombo = new ComboBox<>();
        subCombo.getItems().add(new Subject(0, "GEN", "General", 0, "#6B5B4B", null));
        subCombo.getItems().addAll(academicController.getAllSubjects());
        subCombo.getSelectionModel().selectFirst();
        subCombo.setPrefWidth(155);

        Label errLbl = new Label();
        errLbl.getStyleClass().add("validation-error");
        errLbl.setVisible(false);
        errLbl.setManaged(false);

        Button addBtn = new Button("Add Task");
        addBtn.getStyleClass().add("btn-primary");
        Runnable submitQuickTask = () -> {
            String desc = newTaskField.getText();
            if (desc == null || desc.isBlank()) {
                newTaskField.getStyleClass().add("input-invalid");
                errLbl.setText("Enter a task description.");
                errLbl.setVisible(true);
                errLbl.setManaged(true);
                return;
            }
            Subject sel = subCombo.getValue();
            Integer subId = (sel != null && sel.getSubjectId() > 0) ? sel.getSubjectId() : null;
            academicController.createTask(subId, desc, TaskPriority.MEDIUM, date);
            popup.close();
        };
        addBtn.setOnAction(e -> submitQuickTask.run());
        newTaskField.setOnAction(e -> submitQuickTask.run());

        HBox quickRow = new HBox(8, newTaskField, subCombo, addBtn);
        quickRow.setAlignment(Pos.CENTER_LEFT);

        HBox footer = new HBox();
        footer.setAlignment(Pos.CENTER_RIGHT);
        Button closeBtn = new Button("Close");
        closeBtn.getStyleClass().add("btn-secondary");
        closeBtn.setOnAction(e -> popup.close());
        footer.getChildren().add(closeBtn);

        root.getChildren().addAll(title, scroll, new Separator(), quickAddHeader, quickRow, errLbl, footer);
        Scene scene = new Scene(root, 540, 420);
        GoogleOAuthDialog.applyStylesheet(scene);
        popup.setScene(scene);
        popup.showAndWait();
    }

    private void showEntryDetailPopup(CalendarEntry entry, Map<Integer, Subject> subMap) {
        Stage popup = new Stage();
        popup.initModality(Modality.WINDOW_MODAL);
        if (getScene() != null) {
            popup.initOwner(getScene().getWindow());
        }
        popup.setTitle("Schedule Item Details");

        VBox root = new VBox(12);
        root.setPadding(new Insets(20));
        root.getStyleClass().add("card");

        Label badge = new Label(entry.getSourceType().name().replace('_', ' '));
        badge.getStyleClass().add(entry.getSourceType() == CalendarEntryType.EXAM ? "badge-red" : "badge-purple");

        Label title = new Label(entry.getTitle());
        title.setWrapText(true);
        title.getStyleClass().add("modal-title");

        String courseLine = entry.getCourseName();
        if ((courseLine == null || courseLine.isBlank())
                && entry.getSubjectId() != null && subMap.containsKey(entry.getSubjectId())) {
            Subject s = subMap.get(entry.getSubjectId());
            courseLine = s.getCourseCode() + " — " + s.getTitle();
        }
        Label courseLbl = new Label("Course: " + (courseLine != null ? courseLine : "General"));
        courseLbl.getStyleClass().add("section-label-bold");

        Label dueLbl = new Label("Scheduled / Due: " + entry.getDateTime().format(DETAIL_FMT));
        dueLbl.getStyleClass().add("card-subtitle");

        String descText = entry.getDescription();
        String subUrl = entry.getSubmissionUrl();
        if (entry.getSourceType() == CalendarEntryType.CLASSROOM_ASSIGNMENT) {
            ClassroomAssignment full = academicController.getClassroomAssignmentById(entry.getEntryId());
            if (full != null) {
                descText = full.getDescription();
                subUrl = full.getSubmissionUrl();
            }
        }

        Label descLbl = new Label(descText != null && !descText.isBlank() ? descText : "No additional description.");
        descLbl.setWrapText(true);

        HBox footer = new HBox(10);
        footer.setAlignment(Pos.CENTER_RIGHT);

        if (subUrl != null && !subUrl.isBlank()) {
            final String finalUrl = subUrl;
            Button openGcrBtn = new Button("Open in Google Classroom");
            openGcrBtn.getStyleClass().add("btn-secondary");
            openGcrBtn.setOnAction(e -> {
                SubjectResource urlRes = new SubjectResource(0, 0, "Classroom", "Web References", finalUrl, "URL");
                academicController.openResourceAsync(urlRes, null);
            });
            footer.getChildren().add(openGcrBtn);
        }

        Button closeBtn = new Button("Close");
        closeBtn.getStyleClass().add("btn-primary");
        closeBtn.setOnAction(e -> popup.close());
        footer.getChildren().add(closeBtn);

        root.getChildren().addAll(badge, title, courseLbl, dueLbl, descLbl, footer);
        Scene scene = new Scene(root, 480, 320);
        GoogleOAuthDialog.applyStylesheet(scene);
        popup.setScene(scene);
        popup.showAndWait();
    }

    @Override
    public void onAcademicDataChanged() {
        rebuildSubjectFilters();
        renderCalendar();
    }
}
