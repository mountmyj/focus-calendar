package calendar.service;

import calendar.model.Event;
import calendar.model.RecurrenceRule;
import calendar.model.Reminder;
import calendar.utils.Logger;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 事件查询服务。重复事件按“系列游标”增量展开并缓存，范围查询不再逐日重复生成实例。
 */
public class CalendarService {
    private static volatile CalendarService instance;

    private final Logger logger = Logger.getInstance();
    private List<Event> events = new ArrayList<>();
    private final Map<String, Series> seriesCache = new HashMap<>();

    private CalendarService() {
        logger.logInfo("CalendarService实例已创建");
    }

    public static CalendarService getInstance() {
        if (instance == null) {
            synchronized (CalendarService.class) {
                if (instance == null) {
                    instance = new CalendarService();
                }
            }
        }
        return instance;
    }

    public List<Event> getEventsByDate(LocalDate date) {
        return getEventsInRange(date, date);
    }

    public List<Event> getEventsByWeek(LocalDate date) {
        LocalDate startOfWeek = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        return getEventsInRange(startOfWeek, startOfWeek.plusDays(6));
    }

    public List<Event> getEventsByMonth(LocalDate date) {
        LocalDate first = date.withDayOfMonth(1);
        return getEventsInRange(first, date.withDayOfMonth(date.lengthOfMonth()));
    }

    /**
     * 查询与 [from, to] 有重叠的事件（含重复实例）。区间按天闭区间处理，内部转换为半开时间区间。
     */
    public List<Event> getEventsInRange(LocalDate from, LocalDate to) {
        List<Event> result = new ArrayList<>();
        if (from == null || to == null) {
            return result;
        }
        if (to.isBefore(from)) {
            LocalDate swap = from;
            from = to;
            to = swap;
        }
        LocalDateTime rangeStart = from.atStartOfDay();
        LocalDateTime rangeEnd = to.plusDays(1).atStartOfDay();

        for (Event event : events) {
            if (event == null || event.getStartTime() == null || event.getDuration() == null) {
                continue;
            }
            RecurrenceRule rule = event.getRecurrenceRule();
            if (rule == null || !rule.isRecurring()) {
                if (overlaps(event, rangeStart, rangeEnd)) {
                    result.add(event);
                }
                continue;
            }
            Series series = seriesFor(event);
            ensureGenerated(series, rangeEnd);
            for (Event occurrence : series.occurrences) {
                if (overlaps(occurrence, rangeStart, rangeEnd)) {
                    result.add(occurrence);
                }
            }
        }
        result.sort(Comparator.comparing(Event::getStartTime));
        return result;
    }

    private boolean overlaps(Event event, LocalDateTime rangeStart, LocalDateTime rangeEnd) {
        LocalDateTime start = event.getStartTime();
        LocalDateTime end = start.plus(event.getDuration());
        return start.isBefore(rangeEnd) && end.isAfter(rangeStart);
    }

    private Series seriesFor(Event event) {
        Series series = seriesCache.get(event.getId());
        if (series == null) {
            series = new Series(event);
            seriesCache.put(event.getId(), series);
        }
        return series;
    }

    /** 把系列展开到 until 之前（不含），实例缓存在 Series 中，后续查询只做过滤。 */
    private void ensureGenerated(Series series, LocalDateTime until) {
        int guard = 0;
        while (!series.exhausted && series.lastStart.isBefore(until)) {
            if (++guard > 20000) {
                logger.logInfo("重复事件展开达到上限，已截断: " + series.master.getTitle());
                break;
            }
            LocalDateTime next = series.master.getRecurrenceRule()
                    .getNextOccurrence(series.lastStart, series.generated);
            if (next == null || !next.isAfter(series.lastStart)) {
                series.exhausted = true;
                break;
            }
            series.generated++;
            series.occurrences.add(copyOccurrence(series.master, next, series.generated - 1));
            series.lastStart = next;
        }
    }

    private Event copyOccurrence(Event master, LocalDateTime start, int index) {
        Event occurrence = new Event();
        occurrence.setId(master.getId() + "_occurrence_" + index);
        occurrence.setTitle(master.getTitle());
        occurrence.setDescription(master.getDescription());
        occurrence.setStartTime(start);
        occurrence.setDuration(master.getDuration());
        occurrence.setLocation(master.getLocation());
        occurrence.setAllDay(master.isAllDay());
        occurrence.setColor(master.getColor());
        occurrence.setCategory(master.getCategory());
        occurrence.setRecurrenceRule(null);
        for (Reminder reminder : master.getReminders()) {
            Reminder copy = new Reminder();
            copy.setBeforeDuration(reminder.getBeforeDuration());
            copy.setEnabled(reminder.isEnabled());
            occurrence.addReminder(copy);
        }
        return occurrence;
    }

    public void addEvent(Event event) {
        events.add(event);
        clearCache();
        logger.logInfo("添加事件: " + event.getTitle());
    }

    public boolean updateEvent(String eventId, Event updatedEvent) {
        for (int i = 0; i < events.size(); i++) {
            if (events.get(i).getId().equals(eventId)) {
                updatedEvent.setId(eventId);
                events.set(i, updatedEvent);
                clearCache();
                logger.logInfo("更新事件: " + updatedEvent.getTitle());
                return true;
            }
        }
        return false;
    }

    public boolean deleteEvent(String eventId) {
        for (int i = 0; i < events.size(); i++) {
            if (events.get(i).getId().equals(eventId)) {
                Event deleted = events.remove(i);
                clearCache();
                logger.logInfo("删除事件: " + deleted.getTitle());
                return true;
            }
        }
        return false;
    }

    public Event getEventById(String eventId) {
        if (eventId == null) {
            return null;
        }
        for (Event event : events) {
            if (event.getId().equals(eventId)) {
                return event;
            }
        }
        return null;
    }

    public boolean checkEventConflict(Event newEvent, String excludeEventId) {
        LocalDateTime newStart = newEvent.getStartTime();
        LocalDateTime newEnd = newStart.plus(newEvent.getDuration());
        for (Event event : events) {
            if (excludeEventId != null && event.getId().equals(excludeEventId)) {
                continue;
            }
            LocalDateTime existingStart = event.getStartTime();
            LocalDateTime existingEnd = existingStart.plus(event.getDuration());
            if (newStart.isBefore(existingEnd) && newEnd.isAfter(existingStart)) {
                return true;
            }
        }
        return false;
    }

    public List<Event> getAllEvents() {
        return new ArrayList<>(events);
    }

    public void setEvents(List<Event> events) {
        this.events = events == null ? new ArrayList<>() : new ArrayList<>(events);
        clearCache();
        logger.logInfo("已设置事件列表，共 " + this.events.size() + " 个事件");
    }

    private void clearCache() {
        seriesCache.clear();
    }

    private static class Series {
        final Event master;
        final List<Event> occurrences = new ArrayList<>();
        LocalDateTime lastStart;
        int generated = 1;
        boolean exhausted;

        Series(Event master) {
            this.master = master;
            occurrences.add(master);
            lastStart = master.getStartTime();
        }
    }
}
