package calendar.utils;

import java.time.*;
import java.time.format.*;
import java.time.temporal.*;
import java.util.*;

public class DateTimeUtils {
    // 日期时间格式化器
    public static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    public static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");
    public static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    public static final DateTimeFormatter FULL_DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy年MM月dd日 HH:mm");
    public static final DateTimeFormatter WEEKDAY_FORMATTER = DateTimeFormatter.ofPattern("EEEE");
    public static final DateTimeFormatter MONTH_FORMATTER = DateTimeFormatter.ofPattern("yyyy年MM月");

    // 格式化日期
    public static String formatDate(LocalDate date) {
        return date != null ? date.format(DATE_FORMATTER) : "";
    }

    // 格式化时间
    public static String formatTime(LocalTime time) {
        return time != null ? time.format(TIME_FORMATTER) : "";
    }

    // 格式化日期时间
    public static String formatDateTime(LocalDateTime dateTime) {
        return dateTime != null ? dateTime.format(DATE_TIME_FORMATTER) : "";
    }

    // 格式化完整日期时间（带中文描述）
    public static String formatFullDateTime(LocalDateTime dateTime) {
        return dateTime != null ? dateTime.format(FULL_DATE_TIME_FORMATTER) : "";
    }

    // 格式化星期几
    public static String formatWeekday(LocalDate date) {
        return date != null ? date.format(WEEKDAY_FORMATTER) : "";
    }

    // 格式化月份
    public static String formatMonth(YearMonth yearMonth) {
        return yearMonth != null ? yearMonth.format(MONTH_FORMATTER) : "";
    }

    // 解析日期字符串
    public static LocalDate parseDate(String dateString) {
        try {
            return LocalDate.parse(dateString, DATE_FORMATTER);
        } catch (Exception e) {
            return null;
        }
    }

    // 解析时间字符串
    public static LocalTime parseTime(String timeString) {
        try {
            return LocalTime.parse(timeString, TIME_FORMATTER);
        } catch (Exception e) {
            return null;
        }
    }

    // 解析日期时间字符串
    public static LocalDateTime parseDateTime(String dateTimeString) {
        try {
            return LocalDateTime.parse(dateTimeString, DATE_TIME_FORMATTER);
        } catch (Exception e) {
            return null;
        }
    }

    // 获取本周的日期列表
    public static List<LocalDate> getWeekDays(LocalDate date) {
        List<LocalDate> weekDays = new ArrayList<>(7);
        // 获取本周一
        LocalDate monday = date.minusDays(date.getDayOfWeek().getValue() - 1);
        for (int i = 0; i < 7; i++) {
            weekDays.add(monday.plusDays(i));
        }
        return weekDays;
    }

    // 获取本月的日期列表
    public static List<LocalDate> getMonthDays(YearMonth yearMonth) {
        List<LocalDate> monthDays = new ArrayList<>();
        int daysInMonth = yearMonth.lengthOfMonth();
        for (int i = 1; i <= daysInMonth; i++) {
            monthDays.add(yearMonth.atDay(i));
        }
        return monthDays;
    }

    // 获取某月的所有周（包含前后月份的日期以填充第一周和最后一周）
    public static List<List<LocalDate>> getMonthWeeks(YearMonth yearMonth) {
        List<List<LocalDate>> monthWeeks = new ArrayList<>();
        LocalDate firstDay = yearMonth.atDay(1);
        LocalDate lastDay = yearMonth.atEndOfMonth();
        
        // 计算第一周的第一天（周一）
        LocalDate firstWeekDay = firstDay.minusDays(firstDay.getDayOfWeek().getValue() - 1);
        
        // 计算最后一周的最后一天（周日）
        LocalDate lastWeekDay = lastDay.plusDays(7 - lastDay.getDayOfWeek().getValue());
        
        // 生成每周的日期列表
        LocalDate currentDay = firstWeekDay;
        while (currentDay.isBefore(lastWeekDay.plusDays(1))) {
            List<LocalDate> week = new ArrayList<>();
            for (int i = 0; i < 7; i++) {
                week.add(currentDay);
                currentDay = currentDay.plusDays(1);
            }
            monthWeeks.add(week);
        }
        
        return monthWeeks;
    }

    // 获取两个日期之间的天数差
    public static long daysBetween(LocalDate startDate, LocalDate endDate) {
        return ChronoUnit.DAYS.between(startDate, endDate);
    }

    // 获取两个时间之间的分钟差
    public static long minutesBetween(LocalDateTime startTime, LocalDateTime endTime) {
        return ChronoUnit.MINUTES.between(startTime, endTime);
    }

    // 获取当前时间是否在指定范围内
    public static boolean isTimeBetween(LocalDateTime time, LocalDateTime startTime, LocalDateTime endTime) {
        return !time.isBefore(startTime) && !time.isAfter(endTime);
    }
}