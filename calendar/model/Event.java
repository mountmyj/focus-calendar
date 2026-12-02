package calendar.model;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

public class Event implements Serializable {
    private static final long serialVersionUID = 1L;
    private String id;
    private String title;
    private String description;
    private LocalDateTime startTime;
    private Duration duration;
    private String location;
    private RecurrenceRule recurrenceRule;
    private List<Reminder> reminders;
    private boolean allDay;
    private String color;
    private String category; // 事件分类
    public Event() {
        this.id = generateId();
        this.reminders = new ArrayList<>();
        this.allDay = false;
        this.color = "#3F51B5"; 
        this.category = "默认";
    }

    private String generateId() {
        return "event_" + System.currentTimeMillis() + "_" + (int)(Math.random() * 1000);
    }

    public Event(String title, LocalDateTime startTime, Duration duration) {
        this();
        this.title = title;
        this.startTime = startTime;
        this.duration = duration;
    }
    
    // Getters and Setters
    public String getId() {
        return id;
    }
    // 添加setId方法
    public void setId(String id) {
        this.id = id;
    }
    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        if (title == null || title.trim().isEmpty()) {
            throw new IllegalArgumentException("事件标题不能为空");
        }
        if (title.length() > 100) {
            throw new IllegalArgumentException("事件标题不能超过100个字符");
        }
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public LocalDateTime getStartTime() {
        return startTime;
    }

    public void setStartTime(LocalDateTime startTime) {
        if (startTime == null) {
            throw new IllegalArgumentException("事件开始时间不能为空");
        }
        this.startTime = startTime;
    }

    public LocalDateTime getEndTime() {
        return startTime.plus(duration);
    }

    public Duration getDuration() {
        return duration;
    }

    public void setDuration(Duration duration) {
        if (duration == null || duration.isNegative() || duration.isZero()) {
            throw new IllegalArgumentException("事件持续时间必须为正数");
        }
        this.duration = duration;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public RecurrenceRule getRecurrenceRule() {
        return recurrenceRule;
    }

    public void setRecurrenceRule(RecurrenceRule recurrenceRule) {
        this.recurrenceRule = recurrenceRule;
    }

    public List<Reminder> getReminders() {
        return reminders;
    }

    public void setReminders(List<Reminder> reminders) {
        this.reminders = reminders != null ? reminders : new ArrayList<>();
    }

    public void addReminder(Reminder reminder) {
        if (reminder != null) {
            this.reminders.add(reminder);
        }
    }

    public boolean removeReminder(Reminder reminder) {
        return this.reminders.remove(reminder);
    }

    public boolean isAllDay() {
        return allDay;
    }

    public void setAllDay(boolean allDay) {
        this.allDay = allDay;
    }

    public String getColor() {
        return color;
    }

    public void setColor(String color) {
        this.color = color;
    }
    
    public String getCategory() {
        return category;
    }
    
    public void setCategory(String category) {
        this.category = category;
    }
}