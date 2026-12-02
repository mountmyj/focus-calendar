package calendar.ui;

import calendar.model.Event;
import calendar.model.RecurrenceRule;
import calendar.model.Reminder;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListModel;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Frame;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * 深色事件编辑对话框：紧凑分区布局，自绘日期/数字步进器与颜色选择，避免系统外观的白底控件。
 */
public class EventDialog extends JDialog {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");
    private static final RecurrenceRule.Frequency[] FREQUENCY_ORDER = {
        RecurrenceRule.Frequency.NONE, RecurrenceRule.Frequency.DAILY,
        RecurrenceRule.Frequency.WEEKLY, RecurrenceRule.Frequency.MONTHLY,
        RecurrenceRule.Frequency.YEARLY
    };

    private static final Color[] COLOR_OPTIONS = {
        new Color(0x4C, 0x8D, 0xFF), new Color(0xE0, 0x5A, 0x6B),
        new Color(0x47, 0xB8, 0x81), new Color(0xE8, 0xA3, 0x3D),
        new Color(0xA7, 0x8B, 0xFA), new Color(0xF0, 0x71, 0x67),
        new Color(0x38, 0xBD, 0xF8), new Color(0xC0, 0x84, 0xFC),
        new Color(0xB0, 0xB0, 0xB0), new Color(0x8D, 0x6E, 0x63)
    };

    private final Event original;
    private final boolean isNewEvent;
    private Event result;
    private LocalDate defaultDate;

    private JTextField titleField;
    private JTextField locationField;
    private JTextArea descriptionArea;
    private JScrollPane descriptionScroll;
    private CheckToggle allDayToggle;
    private ValueField startDateField;
    private ValueField startTimeField;
    private ValueField endDateField;
    private ValueField endTimeField;
    private JLabel durationLabel;
    private ColorPicker colorPicker;
    private JPanel recurrenceDetails;
    private final List<FlatButton> frequencyButtons = new ArrayList<>();
    private RecurrenceRule.Frequency frequency = RecurrenceRule.Frequency.NONE;
    private NumberField intervalField;
    private JLabel intervalUnitLabel;
    private CheckToggle endsToggle;
    private JPanel endsDetails;
    private FlatButton countModeButton;
    private FlatButton dateModeButton;
    private NumberField countField;
    private ValueField recurrenceDateField;
    private boolean countMode = true;
    private final DefaultListModel<Reminder> reminderModel = new DefaultListModel<>();
    private JList<Reminder> reminderList;
    private JPanel form;

    public EventDialog(Frame owner, String title, Event event) {
        this(owner, title, event, LocalDate.now());
    }

    public EventDialog(Frame owner, String title, Event event, LocalDate defaultDate) {
        super(owner, title, true);
        this.original = event;
        this.isNewEvent = event == null;
        this.defaultDate = defaultDate;
        initComponents();
        layoutComponents();
        initializeData();
        setSize(580, 780);
        setMinimumSize(new Dimension(540, 640));
        setLocationRelativeTo(owner);
        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(javax.swing.KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "cancel-dialog");
        getRootPane().getActionMap().put("cancel-dialog", new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                dispose();
            }
        });
    }

    public void setDefaultDate(LocalDate date) {
        this.defaultDate = date;
        if (!isNewEvent || startDateField == null || date == null) {
            return;
        }
        try {
            LocalDate oldStartDate = startDateField.getDate();
            LocalTime startTime = startTimeField.getTime();
            LocalDateTime oldStart = LocalDateTime.of(oldStartDate, startTime);
            LocalDateTime oldEnd = LocalDateTime.of(endDateField.getDate(), endTimeField.getTime());
            Duration duration = Duration.between(oldStart, oldEnd);
            if (duration.isNegative() || duration.isZero()) {
                duration = Duration.ofHours(1);
            }
            LocalDateTime start = LocalDateTime.of(date, startTime);
            LocalDateTime end = start.plus(duration);
            startDateField.setText(date.format(DATE_FORMAT));
            endDateField.setText(end.toLocalDate().format(DATE_FORMAT));
            endTimeField.setText(end.toLocalTime().format(TIME_FORMAT));
            recurrenceDateField.setText(date.plusYears(1).format(DATE_FORMAT));
        } catch (Exception ignored) {
            // 日期输入不完整时由用户继续编辑
        }
    }

    public Event getEvent() {
        return result;
    }

    // ------------------------------------------------------------------ 组件

    private void initComponents() {
        titleField = Theme.textField(20);
        titleField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        locationField = Theme.textField(20);
        locationField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        descriptionArea = Theme.textArea(4, 20);
        descriptionScroll = Theme.scroll(descriptionArea, Theme.FIELD);
        descriptionScroll.setBorder(BorderFactory.createLineBorder(Theme.LINE));
        descriptionScroll.setPreferredSize(new Dimension(0, 80));
        descriptionScroll.setMaximumSize(new Dimension(Integer.MAX_VALUE, 80));

        allDayToggle = new CheckToggle("全天事件", this::applyAllDay);

        startDateField = new ValueField(false, this::updateDurationLabel);
        startTimeField = new ValueField(true, this::updateDurationLabel);
        endDateField = new ValueField(false, this::updateDurationLabel);
        endTimeField = new ValueField(true, this::updateDurationLabel);
        durationLabel = Theme.label("", Font.PLAIN, 12, Theme.MUTED);

        colorPicker = new ColorPicker();

        for (RecurrenceRule.Frequency f : FREQUENCY_ORDER) {
            FlatButton button = new FlatButton(frequencyLabel(f));
            button.setPreferredSize(new Dimension(70, 30));
            button.setFont(Theme.font(Font.PLAIN, 12));
            button.addActionListener(e -> setFrequency(f));
            frequencyButtons.add(button);
        }

        intervalField = new NumberField(1, 1, 99, 1);
        intervalUnitLabel = Theme.label("天", Font.PLAIN, 13, Theme.MUTED);

        endsToggle = new CheckToggle("设置结束", value -> {
            endsDetails.setVisible(value);
            revalidateForm();
        });
        endsDetails = new JPanel(new BorderLayout(10, 0));
        endsDetails.setOpaque(false);
        endsDetails.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        countModeButton = new FlatButton("按次数");
        dateModeButton = new FlatButton("按日期");
        countModeButton.setPreferredSize(new Dimension(66, 30));
        dateModeButton.setPreferredSize(new Dimension(66, 30));
        countModeButton.addActionListener(e -> setCountMode(true));
        dateModeButton.addActionListener(e -> setCountMode(false));
        countField = new NumberField(10, 1, 999, 1);
        recurrenceDateField = new ValueField(false, null);

        reminderList = new JList<>(reminderModel);
        reminderList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        reminderList.setCellRenderer(new ReminderRenderer());
        reminderList.setBackground(Theme.FIELD);
        reminderList.setFixedCellHeight(30);

        recurrenceDetails = new JPanel();
        recurrenceDetails.setOpaque(false);
        recurrenceDetails.setLayout(new BoxLayout(recurrenceDetails, BoxLayout.Y_AXIS));
        recurrenceDetails.add(rowWithLabel("间隔", intervalField, intervalUnitLabel));
        recurrenceDetails.add(Box.createVerticalStrut(10));
        endsToggle.setAlignmentX(LEFT_ALIGNMENT);
        recurrenceDetails.add(endsToggle);
        recurrenceDetails.add(Box.createVerticalStrut(6));
        endsDetails.setAlignmentX(LEFT_ALIGNMENT);
        recurrenceDetails.add(endsDetails);
        recurrenceDetails.setVisible(false);

        setCountMode(true);
    }

    private void layoutComponents() {
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.WINDOW);
        root.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        Theme.RoundedPanel card = new Theme.RoundedPanel(new BorderLayout(), Theme.CARD, Theme.LINE, 12);
        root.add(card, BorderLayout.CENTER);

        form = new ScrollablePanel();
        form.setOpaque(false);
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
        form.setBorder(BorderFactory.createEmptyBorder(20, 22, 12, 22));

        addSection("基本信息");
        JPanel titleRow = new JPanel(new GridLayout(1, 2, 16, 0));
        titleRow.setOpaque(false);
        titleRow.setAlignmentX(LEFT_ALIGNMENT);
        titleRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 62));
        titleRow.add(labeledColumn("标题", titleField));
        titleRow.add(labeledColumn("地点", locationField));
        form.add(titleRow);
        form.add(Box.createVerticalStrut(10));

        JPanel colorRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        colorRow.setOpaque(false);
        colorRow.setAlignmentX(LEFT_ALIGNMENT);
        colorRow.add(allDayToggle);
        colorRow.add(Box.createHorizontalStrut(18));
        colorRow.add(colorPicker);
        form.add(colorRow);
        form.add(Box.createVerticalStrut(10));

        addSection("时间");
        JPanel timeRow = new JPanel(new GridLayout(1, 2, 22, 0));
        timeRow.setOpaque(false);
        timeRow.add(timeColumn("开始", startDateField, startTimeField));
        timeRow.add(timeColumn("结束", endDateField, endTimeField));
        timeRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 64));
        timeRow.setAlignmentX(LEFT_ALIGNMENT);
        form.add(timeRow);
        form.add(Box.createVerticalStrut(8));
        JPanel durationRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        durationRow.setOpaque(false);
        durationRow.setAlignmentX(LEFT_ALIGNMENT);
        durationRow.add(Theme.label("时长：", Font.PLAIN, 12, Theme.DIM));
        durationRow.add(durationLabel);
        form.add(durationRow);

        addSection("重复");
        JPanel frequencyRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        frequencyRow.setOpaque(false);
        frequencyRow.setAlignmentX(LEFT_ALIGNMENT);
        for (FlatButton button : frequencyButtons) {
            frequencyRow.add(button);
        }
        form.add(frequencyRow);
        form.add(Box.createVerticalStrut(10));
        recurrenceDetails.setAlignmentX(LEFT_ALIGNMENT);
        form.add(recurrenceDetails);

        addSection("提醒");
        JScrollPane reminderScroll = Theme.scroll(reminderList, Theme.FIELD);
        reminderScroll.setBorder(BorderFactory.createLineBorder(Theme.LINE));
        reminderScroll.setPreferredSize(new Dimension(0, 84));
        reminderScroll.setMaximumSize(new Dimension(Integer.MAX_VALUE, 84));
        reminderScroll.setAlignmentX(LEFT_ALIGNMENT);
        form.add(reminderScroll);
        form.add(Box.createVerticalStrut(8));
        JPanel reminderButtons = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        reminderButtons.setOpaque(false);
        reminderButtons.setAlignmentX(LEFT_ALIGNMENT);
        FlatButton addReminder = new FlatButton("添加提醒", FlatButton.Glyph.PLUS);
        addReminder.setStyle(FlatButton.Style.DARK);
        addReminder.setPreferredSize(new Dimension(102, 30));
        addReminder.addActionListener(e -> addReminder());
        FlatButton removeReminder = new FlatButton("删除提醒");
        removeReminder.setStyle(FlatButton.Style.GHOST);
        removeReminder.setPreferredSize(new Dimension(82, 30));
        removeReminder.addActionListener(e -> {
            int index = reminderList.getSelectedIndex();
            if (index >= 0) {
                reminderModel.remove(index);
            }
        });
        reminderButtons.add(addReminder);
        reminderButtons.add(removeReminder);
        form.add(reminderButtons);

        addSection("描述");
        descriptionScroll.setAlignmentX(LEFT_ALIGNMENT);
        form.add(descriptionScroll);

        JScrollPane formScroll = Theme.scroll(form, Theme.CARD);
        formScroll.setBorder(BorderFactory.createEmptyBorder());
        formScroll.getVerticalScrollBar().setUnitIncrement(24);
        card.add(formScroll, BorderLayout.CENTER);

        JPanel footer = new JPanel(new BorderLayout());
        footer.setOpaque(false);
        footer.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.LINE),
                BorderFactory.createEmptyBorder(12, 22, 14, 22)));
        footer.add(Theme.label("Ctrl+Enter 保存", Font.PLAIN, 11, Theme.DIM), BorderLayout.WEST);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        buttons.setOpaque(false);
        FlatButton cancel = new FlatButton("取消");
        cancel.setStyle(FlatButton.Style.GHOST);
        cancel.setPreferredSize(new Dimension(78, 36));
        cancel.addActionListener(e -> dispose());
        FlatButton save = new FlatButton("保存");
        save.setStyle(FlatButton.Style.ACCENT);
        save.setPreferredSize(new Dimension(88, 36));
        save.setFont(Theme.font(Font.BOLD, 13));
        save.addActionListener(e -> saveEvent());
        buttons.add(cancel);
        buttons.add(save);
        footer.add(buttons, BorderLayout.EAST);
        card.add(footer, BorderLayout.SOUTH);

        setContentPane(root);
        getRootPane().setDefaultButton(save);
        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(javax.swing.KeyStroke.getKeyStroke(KeyEvent.VK_ENTER,
                        java.awt.event.InputEvent.CTRL_DOWN_MASK), "save-dialog");
        getRootPane().getActionMap().put("save-dialog", new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                saveEvent();
            }
        });
    }

    private JPanel labeledColumn(String label, JComponent component) {
        JPanel column = new JPanel();
        column.setOpaque(false);
        column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));
        JLabel fieldLabel = Theme.label(label, Font.PLAIN, 11, Theme.DIM);
        fieldLabel.setAlignmentX(LEFT_ALIGNMENT);
        column.add(fieldLabel);
        column.add(Box.createVerticalStrut(4));
        component.setAlignmentX(LEFT_ALIGNMENT);
        component.setPreferredSize(new Dimension(Math.max(120, component.getPreferredSize().width), 36));
        component.setMinimumSize(new Dimension(0, 36));
        component.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        column.add(component);
        return column;
    }

    private JPanel timeColumn(String title, ValueField dateField, ValueField timeField) {
        JPanel column = new JPanel();
        column.setOpaque(false);
        column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));
        JLabel label = Theme.label(title, Font.PLAIN, 11, Theme.DIM);
        label.setAlignmentX(LEFT_ALIGNMENT);
        column.add(label);
        column.add(Box.createVerticalStrut(5));
        JPanel row = new JPanel();
        row.setOpaque(false);
        row.setLayout(new BoxLayout(row, BoxLayout.X_AXIS));
        row.setAlignmentX(LEFT_ALIGNMENT);
        row.add(dateField);
        row.add(Box.createHorizontalStrut(6));
        row.add(timeField);
        column.add(row);
        return column;
    }

    private JPanel rowWithLabel(String label, JComponent component, JComponent suffix) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        row.setOpaque(false);
        row.setAlignmentX(LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        row.add(Theme.label(label, Font.PLAIN, 12, Theme.MUTED));
        row.add(component);
        if (suffix != null) {
            row.add(suffix);
        }
        return row;
    }

    private void addSection(String title) {
        form.add(Box.createVerticalStrut(16));
        JLabel label = Theme.label(title, Font.BOLD, 13, Theme.TEXT);
        label.setAlignmentX(LEFT_ALIGNMENT);
        form.add(label);
        form.add(Box.createVerticalStrut(8));
    }

    private void revalidateForm() {
        form.revalidate();
        form.repaint();
    }

    // ------------------------------------------------------------------ 数据

    private void initializeData() {
        LocalDate today = LocalDate.now();
        LocalTime now = LocalTime.now().truncatedTo(ChronoUnit.MINUTES);
        if (isNewEvent) {
            LocalDate date = defaultDate != null ? defaultDate : today;
            int remainder = now.getMinute() % 5;
            if (remainder != 0) {
                now = now.plusMinutes(5 - remainder);
            }
            LocalDateTime end = LocalDateTime.of(date, now).plusHours(1);
            startDateField.setText(date.format(DATE_FORMAT));
            startTimeField.setText(now.format(TIME_FORMAT));
            endDateField.setText(end.toLocalDate().format(DATE_FORMAT));
            endTimeField.setText(end.toLocalTime().format(TIME_FORMAT));
            titleField.setText("");
            locationField.setText("");
            descriptionArea.setText("");
            allDayToggle.setSelected(false);
            applyAllDay(false);
            colorPicker.setSelectedColor(COLOR_OPTIONS[0]);
            reminderModel.clear();
            setFrequency(RecurrenceRule.Frequency.NONE);
            endsToggle.setSelected(false);
            endsDetails.setVisible(false);
            countField.setValue(10);
            recurrenceDateField.setText(date.plusYears(1).format(DATE_FORMAT));
        } else {
            titleField.setText(original.getTitle());
            locationField.setText(original.getLocation() == null ? "" : original.getLocation());
            descriptionArea.setText(original.getDescription() == null ? "" : original.getDescription());
            allDayToggle.setSelected(original.isAllDay());
            applyAllDay(original.isAllDay());

            LocalDateTime start = original.getStartTime();
            LocalDateTime end = start.plus(original.getDuration());
            startDateField.setText(start.toLocalDate().format(DATE_FORMAT));
            startTimeField.setText(start.toLocalTime().format(TIME_FORMAT));
            endDateField.setText(end.toLocalDate().format(DATE_FORMAT));
            endTimeField.setText(end.toLocalTime().format(TIME_FORMAT));
            colorPicker.setSelectedColor(Theme.parseColor(original.getColor(), COLOR_OPTIONS[0]));

            reminderModel.clear();
            for (Reminder reminder : original.getReminders()) {
                Reminder copy = new Reminder();
                copy.setBeforeDuration(reminder.getBeforeDuration());
                copy.setEnabled(reminder.isEnabled());
                reminderModel.addElement(copy);
            }

            RecurrenceRule rule = original.getRecurrenceRule();
            if (rule != null && rule.isRecurring()) {
                setFrequency(rule.getFrequency());
                intervalField.setValue(rule.getInterval());
                if (rule.getTotalOccurrences() > 0) {
                    endsToggle.setSelected(true);
                    endsDetails.setVisible(true);
                    setCountMode(true);
                    countField.setValue(rule.getTotalOccurrences());
                    recurrenceDateField.setText(today.plusYears(1).format(DATE_FORMAT));
                } else if (rule.getEndTime() != null) {
                    endsToggle.setSelected(true);
                    endsDetails.setVisible(true);
                    setCountMode(false);
                    recurrenceDateField.setText(rule.getEndTime().toLocalDate().format(DATE_FORMAT));
                }
            } else {
                setFrequency(RecurrenceRule.Frequency.NONE);
            }
        }
        updateDurationLabel();
        updateFrequencyStyles();
        revalidateForm();
    }

    private void applyAllDay(boolean allDay) {
        if (startTimeField == null) {
            return;
        }
        startTimeField.setEnabled(!allDay);
        endTimeField.setEnabled(!allDay);
        if (allDay) {
            startTimeField.setText("00:00");
            endTimeField.setText("23:59");
            if (startDateField != null && endDateField != null) {
                try {
                    LocalDate start = startDateField.getDate();
                    LocalDate end = endDateField.getDate();
                    if (end.isBefore(start)) {
                        endDateField.setText(start.format(DATE_FORMAT));
                    }
                } catch (Exception ignored) {
                    // 输入尚未完整时忽略
                }
            }
        } else if ("00:00".equals(startTimeField.getText().trim())
                && "23:59".equals(endTimeField.getText().trim())) {
            startTimeField.setText("09:00");
            endTimeField.setText("10:00");
        }
        updateDurationLabel();
    }

    private void updateDurationLabel() {
        if (durationLabel == null || allDayToggle == null) {
            return;
        }
        try {
            LocalDateTime start = readDateTime(startDateField, startTimeField,
                    allDayToggle.isSelected(), false);
            LocalDateTime end = readDateTime(endDateField, endTimeField,
                    allDayToggle.isSelected(), true);
            if (allDayToggle.isSelected()) {
                long days = ChronoUnit.DAYS.between(start.toLocalDate(), end.toLocalDate()) + 1;
                durationLabel.setText("全天 · " + days + " 天");
            } else if (!end.isAfter(start)) {
                durationLabel.setText("结束时间需晚于开始时间");
            } else {
                durationLabel.setText(formatDuration(Duration.between(start, end)));
            }
        } catch (Exception e) {
            durationLabel.setText("—");
        }
    }

    private static String formatDuration(Duration duration) {
        long days = duration.toDays();
        long hours = duration.toHours() % 24;
        long minutes = duration.toMinutes() % 60;
        StringBuilder text = new StringBuilder();
        if (days > 0) {
            text.append(days).append("天");
        }
        if (hours > 0) {
            text.append(hours).append("小时");
        }
        if (minutes > 0 || text.length() == 0) {
            text.append(minutes).append("分钟");
        }
        return text.toString();
    }

    private void setFrequency(RecurrenceRule.Frequency f) {
        this.frequency = f;
        intervalUnitLabel.setText(intervalUnit(f));
        recurrenceDetails.setVisible(f != RecurrenceRule.Frequency.NONE);
        updateFrequencyStyles();
        revalidateForm();
    }

    private void updateFrequencyStyles() {
        for (int i = 0; i < frequencyButtons.size() && i < FREQUENCY_ORDER.length; i++) {
            boolean selected = FREQUENCY_ORDER[i] == frequency;
            FlatButton button = frequencyButtons.get(i);
            button.setStyle(selected ? FlatButton.Style.DARK : FlatButton.Style.GHOST);
            button.setTextColor(selected ? Theme.TEXT : Theme.MUTED);
        }
    }

    private void setCountMode(boolean count) {
        this.countMode = count;
        countModeButton.setStyle(count ? FlatButton.Style.DARK : FlatButton.Style.GHOST);
        dateModeButton.setStyle(count ? FlatButton.Style.GHOST : FlatButton.Style.DARK);
        countModeButton.setTextColor(count ? Theme.TEXT : Theme.MUTED);
        dateModeButton.setTextColor(count ? Theme.MUTED : Theme.TEXT);

        endsDetails.removeAll();
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        row.setOpaque(false);
        row.add(countModeButton);
        row.add(dateModeButton);
        row.add(Box.createHorizontalStrut(6));
        if (count) {
            row.add(countField);
            row.add(Theme.label("次", Font.PLAIN, 12, Theme.MUTED));
        } else {
            row.add(Theme.label("至", Font.PLAIN, 12, Theme.MUTED));
            row.add(recurrenceDateField);
        }
        endsDetails.add(row, BorderLayout.CENTER);
        endsDetails.revalidate();
        endsDetails.repaint();
    }

    private static String frequencyLabel(RecurrenceRule.Frequency f) {
        switch (f) {
            case DAILY:
                return "每天";
            case WEEKLY:
                return "每周";
            case MONTHLY:
                return "每月";
            case YEARLY:
                return "每年";
            case NONE:
            default:
                return "不重复";
        }
    }

    private static String intervalUnit(RecurrenceRule.Frequency f) {
        switch (f) {
            case WEEKLY:
                return "周";
            case MONTHLY:
                return "月";
            case YEARLY:
                return "年";
            case DAILY:
            default:
                return "天";
        }
    }

    // ------------------------------------------------------------------ 保存

    private void saveEvent() {
        try {
            String title = titleField.getText().trim();
            if (title.isEmpty()) {
                Dialogs.error(this, "请输入事件标题。");
                titleField.requestFocusInWindow();
                return;
            }
            boolean allDay = allDayToggle.isSelected();
            LocalDateTime start = readDateTime(startDateField, startTimeField, allDay, false);
            LocalDateTime end = readDateTime(endDateField, endTimeField, allDay, true);
            if (!end.isAfter(start)) {
                Dialogs.error(this, "结束时间必须晚于开始时间。");
                return;
            }

            Event event = new Event();
            if (!isNewEvent) {
                event.setId(original.getId());
                event.setCategory(original.getCategory());
            }
            event.setTitle(title);
            event.setDescription(descriptionArea.getText().trim());
            event.setLocation(locationField.getText().trim());
            event.setAllDay(allDay);
            event.setColor(colorPicker.getSelectedHex());
            event.setStartTime(start);
            event.setDuration(Duration.between(start, end));
            event.setRecurrenceRule(buildRecurrence(start));
            for (int i = 0; i < reminderModel.size(); i++) {
                Reminder source = reminderModel.get(i);
                Reminder copy = new Reminder();
                copy.setBeforeDuration(source.getBeforeDuration());
                copy.setEnabled(source.isEnabled());
                event.addReminder(copy);
            }
            this.result = event;
            dispose();
        } catch (DateTimeParseException e) {
            Dialogs.error(this, "日期格式应为 yyyy-MM-dd，时间格式应为 HH:mm。");
        } catch (IllegalArgumentException e) {
            Dialogs.error(this, e.getMessage());
        }
    }

    private RecurrenceRule buildRecurrence(LocalDateTime start) {
        if (frequency == RecurrenceRule.Frequency.NONE) {
            return null;
        }
        RecurrenceRule rule = new RecurrenceRule();
        rule.setFrequency(frequency);
        int interval = intervalField.getValue();
        if (interval < 1) {
            throw new IllegalArgumentException("重复间隔必须大于 0。");
        }
        rule.setInterval(interval);
        rule.setTotalOccurrences(-1);
        rule.setEndTime(null);
        if (endsToggle.isSelected()) {
            if (countMode) {
                int count = countField.getValue();
                if (count < 1) {
                    throw new IllegalArgumentException("重复次数必须大于 0。");
                }
                rule.setTotalOccurrences(count);
            } else {
                LocalDate endDate = recurrenceDateField.getDate();
                if (endDate.isBefore(start.toLocalDate())) {
                    throw new IllegalArgumentException("重复结束日期不能早于开始日期。");
                }
                rule.setEndTime(endDate.atTime(23, 59, 59));
            }
        }
        return rule;
    }

    private LocalDateTime readDateTime(ValueField dateField, ValueField timeField,
            boolean allDay, boolean end) {
        LocalDate date = dateField.getDate();
        LocalTime time;
        if (allDay) {
            time = end ? LocalTime.of(23, 59) : LocalTime.MIDNIGHT;
        } else {
            time = timeField.getTime();
        }
        return LocalDateTime.of(date, time);
    }

    private void addReminder() {
        Reminder reminder = new ReminderPicker(this).pick();
        if (reminder != null) {
            reminderModel.addElement(reminder);
        }
    }

    // ------------------------------------------------------------------ 自绘控件

    /** 圆角方形开关（替代 JCheckBox，避免系统白色方块）。 */
    private class CheckToggle extends JComponent {
        private final String text;
        private final Consumer<Boolean> onChange;
        private boolean selected;
        private boolean hover;

        CheckToggle(String text, Consumer<Boolean> onChange) {
            this.text = text;
            this.onChange = onChange;
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    if (isEnabled()) {
                        setSelected(!selected);
                        if (CheckToggle.this.onChange != null) {
                            CheckToggle.this.onChange.accept(selected);
                        }
                    }
                }

                @Override
                public void mouseEntered(MouseEvent e) {
                    hover = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hover = false;
                    repaint();
                }
            });
        }

        boolean isSelected() {
            return selected;
        }

        void setSelected(boolean selected) {
            this.selected = selected;
            repaint();
        }

        @Override
        public Dimension getPreferredSize() {
            int width = getFontMetrics(Theme.font(Font.PLAIN, 13)).stringWidth(text) + 36;
            return new Dimension(width, 26);
        }

        @Override
        public Dimension getMaximumSize() {
            return new Dimension(Integer.MAX_VALUE, 26);
        }

        @Override
        public Dimension getMinimumSize() {
            return getPreferredSize();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int size = 18;
            int y = (getHeight() - size) / 2;
            if (selected) {
                g2.setColor(Theme.ACCENT);
                g2.fillRoundRect(0, y, size, size, 5, 5);
                g2.setColor(Theme.ON_ACCENT);
                g2.setStroke(new java.awt.BasicStroke(2f, java.awt.BasicStroke.CAP_ROUND,
                        java.awt.BasicStroke.JOIN_ROUND));
                g2.drawLine(4, y + 9, 8, y + 13);
                g2.drawLine(8, y + 13, 14, y + 5);
            } else {
                g2.setColor(hover ? Theme.CONTROL_HOVER : Theme.FIELD);
                g2.fillRoundRect(0, y, size, size, 5, 5);
                g2.setColor(Theme.LINE);
                g2.drawRoundRect(0, y, size - 1, size - 1, 5, 5);
            }
            g2.setFont(Theme.font(Font.PLAIN, 13));
            g2.setColor(isEnabled() ? Theme.TEXT : Theme.DISABLED);
            java.awt.FontMetrics fm = g2.getFontMetrics();
            int baseline = (getHeight() + fm.getAscent() - fm.getDescent()) / 2;
            g2.drawString(text, size + 9, baseline);
            g2.dispose();
        }
    }

    /** 日期/时间输入框：可直接输入，也可用右侧上下三角步进。 */
    private class ValueField extends JPanel {
        private final JTextField field;
        private final boolean timeField;
        private final FlatButton up;
        private final FlatButton down;
        private final Runnable onChange;

        ValueField(boolean timeField, Runnable onChange) {
            this.timeField = timeField;
            this.onChange = onChange;
            setOpaque(false);
            setLayout(new BorderLayout(4, 0));
            field = Theme.textField(timeField ? 5 : 10);
            field.setHorizontalAlignment(SwingConstants.CENTER);
            field.setFont(Theme.font(Font.PLAIN, 13));
            int width = timeField ? 60 : 100;
            field.setPreferredSize(new Dimension(width, 34));
            field.setMaximumSize(new Dimension(width, 34));

            JPanel arrows = new JPanel(new GridLayout(2, 1, 0, 2));
            arrows.setOpaque(false);
            up = new FlatButton("", FlatButton.Glyph.TRIANGLE_UP);
            down = new FlatButton("", FlatButton.Glyph.TRIANGLE_DOWN);
            for (FlatButton button : new FlatButton[]{up, down}) {
                button.setStyle(FlatButton.Style.DARK);
                button.setPreferredSize(new Dimension(22, 16));
                button.setRadius(4);
                button.setHorizontalPadding(2);
            }
            arrows.add(up);
            arrows.add(down);
            add(field, BorderLayout.CENTER);
            add(arrows, BorderLayout.EAST);

            up.addActionListener(e -> step(1));
            down.addActionListener(e -> step(-1));
            field.getDocument().addDocumentListener(new DocumentListener() {
                @Override
                public void insertUpdate(DocumentEvent e) {
                    notifyChange();
                }

                @Override
                public void removeUpdate(DocumentEvent e) {
                    notifyChange();
                }

                @Override
                public void changedUpdate(DocumentEvent e) {
                    notifyChange();
                }
            });
        }

        private void notifyChange() {
            if (onChange != null) {
                onChange.run();
            }
        }

        private void step(int direction) {
            try {
                if (timeField) {
                    LocalTime time = getTime().plusMinutes(direction * 15L);
                    setText(time.format(TIME_FORMAT));
                } else {
                    LocalDate date = getDate().plusDays(direction);
                    setText(date.format(DATE_FORMAT));
                }
            } catch (Exception ignored) {
                // 非法输入时忽略步进
            }
        }

        LocalDate getDate() {
            return LocalDate.parse(field.getText().trim(), DATE_FORMAT);
        }

        LocalTime getTime() {
            return LocalTime.parse(field.getText().trim(), TIME_FORMAT);
        }

        String getText() {
            return field.getText();
        }

        void setText(String text) {
            field.setText(text);
        }

        @Override
        public void setEnabled(boolean enabled) {
            super.setEnabled(enabled);
            field.setEnabled(enabled);
            up.setEnabled(enabled);
            down.setEnabled(enabled);
        }
    }

    /** 数字输入框，带上下步进。 */
    private class NumberField extends JPanel {
        private final JTextField field;
        private final int min;
        private final int max;
        private final int step;

        NumberField(int value, int min, int max, int step) {
            this.min = min;
            this.max = max;
            this.step = step;
            setOpaque(false);
            setLayout(new BorderLayout(4, 0));
            field = Theme.textField(3);
            field.setHorizontalAlignment(SwingConstants.CENTER);
            field.setFont(Theme.font(Font.PLAIN, 13));
            field.setText(String.valueOf(value));
            field.setPreferredSize(new Dimension(56, 34));
            field.setMaximumSize(new Dimension(56, 34));

            JPanel arrows = new JPanel(new GridLayout(2, 1, 0, 2));
            arrows.setOpaque(false);
            FlatButton up = new FlatButton("", FlatButton.Glyph.TRIANGLE_UP);
            FlatButton down = new FlatButton("", FlatButton.Glyph.TRIANGLE_DOWN);
            for (FlatButton button : new FlatButton[]{up, down}) {
                button.setStyle(FlatButton.Style.DARK);
                button.setPreferredSize(new Dimension(22, 16));
                button.setRadius(4);
                button.setHorizontalPadding(2);
            }
            arrows.add(up);
            arrows.add(down);
            add(field, BorderLayout.CENTER);
            add(arrows, BorderLayout.EAST);

            up.addActionListener(e -> setValue(getValue() + step));
            down.addActionListener(e -> setValue(getValue() - step));
        }

        int getValue() {
            return clamp(parse(field.getText()));
        }

        void setValue(int value) {
            field.setText(String.valueOf(clamp(value)));
        }

        private int clamp(int value) {
            return Math.max(min, Math.min(max, value));
        }

        private int parse(String text) {
            try {
                return Integer.parseInt(text.trim());
            } catch (NumberFormatException e) {
                return min;
            }
        }
    }

    /** 颜色色板选择器。 */
    private class ColorPicker extends JPanel {
        private final List<Color> colors = new ArrayList<>();
        private Color selected;

        ColorPicker() {
            setOpaque(false);
            setLayout(new FlowLayout(FlowLayout.LEFT, 8, 0));
            for (Color color : COLOR_OPTIONS) {
                colors.add(color);
            }
            rebuild();
        }

        void setSelectedColor(Color color) {
            if (!colors.contains(color)) {
                colors.add(color);
                rebuild();
            }
            selected = color;
            repaint();
        }

        String getSelectedHex() {
            return toHex(selected == null ? COLOR_OPTIONS[0] : selected);
        }

        private void rebuild() {
            removeAll();
            for (Color color : colors) {
                Swatch swatch = new Swatch(color);
                swatch.setToolTipText(toHex(color));
                add(swatch);
            }
            revalidate();
            repaint();
        }

        private String toHex(Color color) {
            return String.format("#%02x%02x%02x", color.getRed(), color.getGreen(), color.getBlue());
        }

        private class Swatch extends JComponent {
            private final Color color;
            private boolean hover;

            Swatch(Color color) {
                this.color = color;
                setOpaque(false);
                setPreferredSize(new Dimension(26, 26));
                setMaximumSize(new Dimension(26, 26));
                setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                addMouseListener(new MouseAdapter() {
                    @Override
                    public void mouseClicked(MouseEvent e) {
                        selected = color;
                        repaint();
                    }

                    @Override
                    public void mouseEntered(MouseEvent e) {
                        hover = true;
                        repaint();
                    }

                    @Override
                    public void mouseExited(MouseEvent e) {
                        hover = false;
                        repaint();
                    }
                });
            }

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(color);
                g2.fillRoundRect(1, 1, 24, 24, 7, 7);
                if (color.equals(selected)) {
                    g2.setColor(Theme.TEXT);
                    g2.setStroke(new java.awt.BasicStroke(2f));
                    g2.drawRoundRect(0, 0, 25, 25, 8, 8);
                } else if (hover) {
                    g2.setColor(Theme.alpha(Color.WHITE, 90));
                    g2.drawRoundRect(0, 0, 25, 25, 8, 8);
                }
                g2.dispose();
            }
        }
    }

    private class ReminderRenderer extends JLabel implements ListCellRenderer<Reminder> {
        ReminderRenderer() {
            setOpaque(true);
            setFont(Theme.font(Font.PLAIN, 12));
            setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
        }

        @Override
        public Component getListCellRendererComponent(JList<? extends Reminder> list, Reminder value,
                int index, boolean isSelected, boolean cellHasFocus) {
            setText(value == null ? "" : value.getFriendlyDescription());
            setBackground(isSelected ? Theme.CONTROL : Theme.FIELD);
            setForeground(isSelected ? Theme.TEXT : Theme.MUTED);
            return this;
        }
    }

    /** 添加提醒的小对话框。 */
    private static class ReminderPicker extends JDialog {
        private static final String[] PRESETS = {"5分钟前", "15分钟前", "30分钟前", "1小时前", "1天前"};
        private static final int[] PRESET_VALUES = {5, 15, 30, 1, 1};
        private static final int[] PRESET_FACTORS = {1, 1, 1, 60, 1440};
        private Reminder result;
        private int amount = 15;
        private int unitMinutes = 1;
        private JLabel preview;
        private JTextField amountField;
        private final FlatButton[] unitButtons = new FlatButton[3];

        ReminderPicker(EventDialog owner) {
            super(owner, "添加提醒", true);
            setResizable(false);
            JPanel root = new JPanel(new BorderLayout());
            root.setBackground(Theme.WINDOW);
            root.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
            Theme.RoundedPanel card = new Theme.RoundedPanel(new BorderLayout(0, 14), Theme.CARD,
                    Theme.LINE, 12);
            card.setBorder(BorderFactory.createEmptyBorder(18, 20, 16, 20));

            JPanel content = new JPanel();
            content.setOpaque(false);
            content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));

            JLabel presetLabel = Theme.label("快捷选择", Font.PLAIN, 11, Theme.DIM);
            presetLabel.setAlignmentX(LEFT_ALIGNMENT);
            content.add(presetLabel);
            content.add(Box.createVerticalStrut(6));
            JPanel presets = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
            presets.setOpaque(false);
            presets.setAlignmentX(LEFT_ALIGNMENT);
            content.add(presets);
            content.add(Box.createVerticalStrut(14));

            JLabel customLabel = Theme.label("自定义提前时间", Font.PLAIN, 11, Theme.DIM);
            customLabel.setAlignmentX(LEFT_ALIGNMENT);
            content.add(customLabel);
            content.add(Box.createVerticalStrut(6));
            JPanel custom = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
            custom.setOpaque(false);
            custom.setAlignmentX(LEFT_ALIGNMENT);
            amountField = Theme.textField(4);
            amountField.setText("15");
            amountField.setPreferredSize(new Dimension(64, 34));
            amountField.getDocument().addDocumentListener(new DocumentListener() {
                @Override
                public void insertUpdate(DocumentEvent e) {
                    refreshAmount();
                }

                @Override
                public void removeUpdate(DocumentEvent e) {
                    refreshAmount();
                }

                @Override
                public void changedUpdate(DocumentEvent e) {
                    refreshAmount();
                }
            });
            custom.add(amountField);

            String[] unitLabels = {"分钟", "小时", "天"};
            int[] factors = {1, 60, 1440};
            for (int i = 0; i < unitLabels.length; i++) {
                final int index = i;
                FlatButton button = new FlatButton(unitLabels[i]);
                button.setPreferredSize(new Dimension(52, 32));
                button.setStyle(i == 0 ? FlatButton.Style.DARK : FlatButton.Style.GHOST);
                button.addActionListener(e -> selectUnit(index, factors[index]));
                unitButtons[i] = button;
                custom.add(button);
            }
            content.add(custom);
            content.add(Box.createVerticalStrut(12));

            preview = Theme.label("", Font.PLAIN, 12, Theme.ACCENT);
            preview.setAlignmentX(LEFT_ALIGNMENT);
            content.add(preview);
            card.add(content, BorderLayout.CENTER);

            for (int i = 0; i < PRESETS.length; i++) {
                final int value = PRESET_VALUES[i];
                final int factor = PRESET_FACTORS[i];
                final int unitIndex = factor == 1 ? 0 : factor == 60 ? 1 : 2;
                FlatButton button = new FlatButton(PRESETS[i]);
                button.setStyle(FlatButton.Style.GHOST);
                button.setFont(Theme.font(Font.PLAIN, 12));
                button.setPreferredSize(new Dimension(78, 30));
                button.addActionListener(e -> {
                    amount = value;
                    unitMinutes = factor;
                    amountField.setText(String.valueOf(value));
                    selectUnit(unitIndex, factor);
                });
                presets.add(button);
            }

            JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
            buttons.setOpaque(false);
            FlatButton cancel = new FlatButton("取消");
            cancel.setStyle(FlatButton.Style.GHOST);
            cancel.setPreferredSize(new Dimension(72, 34));
            cancel.addActionListener(e -> dispose());
            FlatButton add = new FlatButton("添加");
            add.setStyle(FlatButton.Style.ACCENT);
            add.setPreferredSize(new Dimension(78, 34));
            add.addActionListener(e -> {
                refreshAmount();
                int minutes = amount * unitMinutes;
                if (minutes <= 0) {
                    Dialogs.error(this, "提醒时间必须大于 0。");
                    return;
                }
                result = new Reminder();
                result.setMinutesBefore(minutes);
                dispose();
            });
            buttons.add(cancel);
            buttons.add(add);
            card.add(buttons, BorderLayout.SOUTH);

            root.add(card, BorderLayout.CENTER);
            setContentPane(root);
            updatePreview();
            pack();
            setLocationRelativeTo(owner);
        }

        Reminder pick() {
            setVisible(true);
            return result;
        }

        private void selectUnit(int index, int factor) {
            unitMinutes = factor;
            for (int i = 0; i < unitButtons.length; i++) {
                if (unitButtons[i] != null) {
                    unitButtons[i].setStyle(i == index ? FlatButton.Style.DARK : FlatButton.Style.GHOST);
                    unitButtons[i].setTextColor(i == index ? Theme.TEXT : Theme.MUTED);
                }
            }
            updatePreview();
        }

        private void refreshAmount() {
            try {
                amount = Integer.parseInt(amountField.getText().trim());
            } catch (NumberFormatException e) {
                amount = 0;
            }
            updatePreview();
        }

        private void updatePreview() {
            if (preview == null) {
                return;
            }
            int minutes = amount * unitMinutes;
            preview.setText(minutes > 0 ? "提前 " + describe(minutes) + " 提醒" : "请输入有效时间");
        }

        private String describe(int minutes) {
            if (minutes < 60) {
                return minutes + " 分钟";
            }
            if (minutes < 1440) {
                int hours = minutes / 60;
                int rest = minutes % 60;
                return rest == 0 ? hours + " 小时" : hours + " 小时 " + rest + " 分钟";
            }
            int days = minutes / 1440;
            int rest = minutes % 1440;
            return rest == 0 ? days + " 天" : days + " 天 " + rest + " 分钟";
        }
    }

    /** 让表单在滚动视口中横向填满。 */
    private static class ScrollablePanel extends JPanel implements Scrollable {
        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
            return 24;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
            return 160;
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }
}
