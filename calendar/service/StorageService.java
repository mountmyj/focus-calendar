package calendar.service;

import calendar.model.Event;
import calendar.model.RecurrenceRule;
import calendar.model.Reminder;
import calendar.model.RecurrenceRule.Frequency;
import calendar.utils.Logger;
import java.io.*;
import java.time.*;
import java.time.format.*;
import java.util.*;

/**
 * 存储服务类，用于事件数据的持久化存储
 */
public class StorageService {
    private static StorageService instance;
    private static final String EVENTS_FILE = "events.ser";
    private static final String EVENTS_TEXT_FILE = "events.txt";
    private static final String REMINDER_TRIGGERED_FILE = "triggered_reminders.ser";
    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final Logger logger = Logger.getInstance();

    // 单例模式
    private StorageService() {
    }

    public static synchronized StorageService getInstance() {
        if (instance == null) {
            instance = new StorageService();
        }
        return instance;
    }

    // 保存事件到文件
    public void saveEvents(List<Event> events) {
        // 保存为序列化格式
        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream(EVENTS_FILE))) {
            oos.writeObject(events);
            logger.logInfo("成功保存了 " + events.size() + " 个事件到文件");
        } catch (IOException e) {
            logger.logError("保存事件失败", e);
        }

        // 保存为文本格式作为备份
        try {
            saveEventsAsText(events);
            logger.logInfo("成功将事件保存为文本格式备份");
        } catch (IOException e) {
            logger.logError("保存事件文本备份失败", e);
        }
    }

    // 从文件加载事件
    public List<Event> loadEvents() {
        List<Event> events = new ArrayList<>();
        
        // 尝试从序列化文件加载
        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(EVENTS_FILE))) {
            events = (List<Event>) ois.readObject();
            logger.logInfo("成功从文件加载了 " + events.size() + " 个事件");
        } catch (FileNotFoundException e) {
            // 序列化文件不存在时回退文本备份（原实现直接返回空列表，备份形同虚设）
            try {
                events = loadEventsFromText();
                logger.logInfo("成功从文本备份加载了 " + events.size() + " 个事件");
            } catch (IOException ex) {
                logger.logInfo("事件文件不存在，创建新的事件列表");
            }
        } catch (IOException | ClassNotFoundException e) {
            logger.logError("加载事件失败，尝试从文本备份加载", e);
            
            // 尝试从文本备份加载
            try {
                events = loadEventsFromText();
                logger.logInfo("成功从文本备份加载了 " + events.size() + " 个事件");
            } catch (IOException ex) {
                logger.logError("从文本备份加载事件也失败", ex);
            }
        }
        
        return events;
    }

    // 将事件保存为文本格式
    private void saveEventsAsText(List<Event> events) throws IOException {
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(EVENTS_TEXT_FILE))) {
            for (Event event : events) {
                String eventText = eventToText(event);
                writer.write(eventText);
                writer.newLine();
            }
        }
    }

    // 从文本格式加载事件
    private List<Event> loadEventsFromText() throws IOException {
        List<Event> events = new ArrayList<>();
        
        try (BufferedReader reader = new BufferedReader(new FileReader(EVENTS_TEXT_FILE))) {
            String line;
            while ((line = reader.readLine()) != null) {
                Event event = textToEvent(line);
                if (event != null) {
                    events.add(event);
                }
            }
        }
        
        return events;
    }

    // 将事件转换为文本格式
    private String eventToText(Event event) {
        StringBuilder sb = new StringBuilder();
        
        // 保存基本信息
        sb.append(event.getId()).append("|");
        sb.append(escape(event.getTitle())).append("|");
        sb.append(escape(event.getDescription())).append("|");
        sb.append(event.getStartTime().format(DATE_TIME_FORMATTER)).append("|");
        sb.append(event.getDuration().getSeconds()).append("|");
        sb.append(escape(event.getLocation())).append("|");
        sb.append(event.isAllDay() ? "1" : "0").append("|");
        sb.append(escape(event.getColor())).append("|");
        sb.append(escape(event.getCategory())).append("|");
        
        // 保存重复规则（结束时间含冒号，必须转义）
        if (event.getRecurrenceRule() != null) {
            RecurrenceRule rule = event.getRecurrenceRule();
            sb.append(rule.getFrequency().ordinal()).append(":");
            sb.append(rule.getInterval()).append(":");
            sb.append(rule.getTotalOccurrences()).append(":");
            sb.append(rule.getEndTime() != null ? escape(rule.getEndTime().format(DATE_TIME_FORMATTER)) : "").append(":");
        } else {
            sb.append("|");
        }
        
        // 保存提醒
        sb.append("|");
        for (Reminder reminder : event.getReminders()) {
            sb.append(reminder.getBeforeDuration().getSeconds()).append(":");
            sb.append(reminder.isEnabled() ? "1" : "0").append(",");
        }
        
        return sb.toString();
    }

   

    // 转义特殊字符：必须先转义反斜杠，否则后续引入的转义符会被二次破坏
    private String escape(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("\\", "\\\\")
                   .replace("|", "\\|")
                   .replace(":", "\\:")
                   .replace(",", "\\,")
                   .replace("\n", "\\n")
                   .replace("\r", "\\r");
    }

    // 反转义：单遍扫描，避免链式 replace 在嵌套转义时错位
    private String unescape(String text) {
        if (text == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\\' && i + 1 < text.length()) {
                char next = text.charAt(i + 1);
                if (next == '|' || next == ':' || next == ',' || next == '\\') {
                    sb.append(next);
                    i++;
                    continue;
                }
                if (next == 'n') {
                    sb.append('\n');
                    i++;
                    continue;
                }
                if (next == 'r') {
                    sb.append('\r');
                    i++;
                    continue;
                }
            }
            sb.append(c);
        }
        return sb.toString();
    }

    // 按未转义的分隔符切分（字段内含 \| \: \, 等转义符时不能直接 split）
    private List<String> splitUnescaped(String text, char delimiter) {
        List<String> parts = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\\' && i + 1 < text.length()) {
                sb.append(c).append(text.charAt(i + 1));
                i++;
                continue;
            }
            if (c == delimiter) {
                parts.add(sb.toString());
                sb.setLength(0);
                continue;
            }
            sb.append(c);
        }
        parts.add(sb.toString());
        return parts;
    }

    // 保存已触发的提醒
    public void saveTriggeredReminders(Set<String> triggeredReminders) {
        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream(REMINDER_TRIGGERED_FILE))) {
            oos.writeObject(triggeredReminders);
            logger.logInfo("成功保存了已触发的提醒记录");
        } catch (IOException e) {
            logger.logError("保存已触发的提醒记录失败", e);
        }
    }

    // 加载已触发的提醒
    public Set<String> loadTriggeredReminders() {
        Set<String> triggeredReminders = new HashSet<>();
        
        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(REMINDER_TRIGGERED_FILE))) {
            triggeredReminders = (Set<String>) ois.readObject();
            logger.logInfo("成功加载了已触发的提醒记录");
        } catch (FileNotFoundException e) {
            logger.logInfo("已触发的提醒记录文件不存在");
        } catch (IOException | ClassNotFoundException e) {
            logger.logError("加载已触发的提醒记录失败", e);
        }
        
        return triggeredReminders;
    }
    // 从文本格式转换为事件
    private Event textToEvent(String text) {
        try {
            List<String> parts = splitUnescaped(text, '|');
            if (parts.size() < 10) {
                return null;
            }

            Event event = new Event();
            event.setId(parts.get(0));
            event.setTitle(unescape(parts.get(1)));
            event.setDescription(unescape(parts.get(2)));
            event.setStartTime(LocalDateTime.parse(parts.get(3), DATE_TIME_FORMATTER));
            event.setDuration(Duration.ofSeconds(Long.parseLong(parts.get(4))));
            event.setLocation(unescape(parts.get(5)));
            event.setAllDay(parts.get(6).equals("1"));
            event.setColor(unescape(parts.get(7)));
            event.setCategory(unescape(parts.get(8)));

            // 解析重复规则
            if (!parts.get(9).isEmpty()) {
                List<String> ruleParts = splitUnescaped(parts.get(9), ':');
                if (ruleParts.size() >= 4) {
                    RecurrenceRule rule = new RecurrenceRule();
                    rule.setFrequency(Frequency.values()[Integer.parseInt(ruleParts.get(0))]);
                    rule.setInterval(Integer.parseInt(ruleParts.get(1)));
                    rule.setTotalOccurrences(ruleParts.get(2).isEmpty() ? -1 : Integer.parseInt(ruleParts.get(2)));
                    rule.setEndTime(ruleParts.get(3).isEmpty() ? null
                            : LocalDateTime.parse(unescape(ruleParts.get(3)), DATE_TIME_FORMATTER));
                    event.setRecurrenceRule(rule);
                }
            }

            // 解析提醒
            if (parts.size() > 10 && !parts.get(10).isEmpty()) {
                for (String reminderStr : splitUnescaped(parts.get(10), ',')) {
                    if (!reminderStr.isEmpty()) {
                        List<String> reminderParts = splitUnescaped(reminderStr, ':');
                        if (reminderParts.size() >= 2) {
                            Reminder reminder = new Reminder();
                            reminder.setBeforeDuration(Duration.ofSeconds(Long.parseLong(reminderParts.get(0))));
                            reminder.setEnabled(reminderParts.get(1).equals("1"));
                            event.addReminder(reminder);
                        }
                    }
                }
            }

            return event;
        } catch (Exception e) {
            logger.logError("解析事件文本失败", e);
            return null;
        }
    }
}