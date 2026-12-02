package calendar.utils;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.Map;

/**
 * 农历转换工具类
 * 公历 <-> 农历（1900-2049，标准压缩表算法），另含二十四节气与公历/农历节日查询。
 */
public class LunarUtils {
    // 农历年度数据表（1900-2049），经典编码：
    // 位 0-3：闰月月份（0 表示无闰月）；位 4-15：第 1-12 月大小月（1=30 天）；位 16：闰月大小月
    private static final int[] LUNAR_DATA = {
        0x04bd8, 0x04ae0, 0x0a570, 0x054d5, 0x0d260, 0x0d950, 0x16554, 0x056a0, 0x09ad0, 0x055d2,
        0x04ae0, 0x0a5b6, 0x0a4d0, 0x0d250, 0x1d255, 0x0b540, 0x0d6a0, 0x0ada2, 0x095b0, 0x14977,
        0x04970, 0x0a4b0, 0x0b4b5, 0x06a50, 0x06d40, 0x1ab54, 0x02b60, 0x09570, 0x052f2, 0x04970,
        0x06566, 0x0d4a0, 0x0ea50, 0x16a95, 0x05ad0, 0x02b60, 0x186e3, 0x092e0, 0x1c8d7, 0x0c950,
        0x0d4a0, 0x1d8a6, 0x0b550, 0x056a0, 0x1a5b4, 0x025d0, 0x092d0, 0x0d2b2, 0x0a950, 0x0b557,
        0x06ca0, 0x0b550, 0x15355, 0x04da0, 0x0a5d0, 0x14573, 0x052d0, 0x0a9a8, 0x0e950, 0x06aa0,
        0x0aea6, 0x0ab50, 0x04b60, 0x0aae4, 0x0a570, 0x05260, 0x0f263, 0x0d950, 0x05b57, 0x056a0,
        0x096d0, 0x04dd5, 0x04ad0, 0x0a4d0, 0x0d4d4, 0x0d250, 0x0d558, 0x0b540, 0x0b6a0, 0x195a6,
        0x095b0, 0x049b0, 0x0a974, 0x0a4b0, 0x0b27a, 0x06a50, 0x06d40, 0x0af46, 0x0ab60, 0x09570,
        0x04af5, 0x04970, 0x064b0, 0x074a3, 0x0ea50, 0x06b58, 0x055c0, 0x0ab60, 0x096d5, 0x092e0,
        0x0c960, 0x0d954, 0x0d4a0, 0x0da50, 0x07552, 0x056a0, 0x0abb7, 0x025d0, 0x092d0, 0x0cab5,
        0x0a950, 0x0b4a0, 0x0baa4, 0x0ad50, 0x055d9, 0x04ba0, 0x0a5b0, 0x15176, 0x052b0, 0x0a930,
        0x07954, 0x06aa0, 0x0ad50, 0x05b52, 0x04b60, 0x0a6e6, 0x0a4e0, 0x0d260, 0x0ea65, 0x0d530,
        0x05aa0, 0x076a3, 0x096d0, 0x04bd7, 0x04ad0, 0x0a4d0, 0x1d0b6, 0x0d250, 0x0d520, 0x0dd45,
        0x0b5a0, 0x056d0, 0x055b2, 0x049b0, 0x0a577, 0x0a4b0, 0x0aa50, 0x1b255, 0x06d20, 0x0ada0
    };

    private static final String[] LUNAR_MONTH_NAMES = {
        "正月", "二月", "三月", "四月", "五月", "六月",
        "七月", "八月", "九月", "十月", "冬月", "腊月"
    };

    private static final String[] LUNAR_DAY_NAMES = {
        "初一", "初二", "初三", "初四", "初五", "初六", "初七", "初八", "初九", "初十",
        "十一", "十二", "十三", "十四", "十五", "十六", "十七", "十八", "十九", "二十",
        "廿一", "廿二", "廿三", "廿四", "廿五", "廿六", "廿七", "廿八", "廿九", "三十"
    };

    // 农历节日（农历月-日）
    private static final Map<String, String> LUNAR_FESTIVALS = new HashMap<>();
    // 公历节日（公历月-日）
    private static final Map<String, String> SOLAR_FESTIVALS = new HashMap<>();

    static {
        LUNAR_FESTIVALS.put("01-01", "春节");
        LUNAR_FESTIVALS.put("01-15", "元宵节");
        LUNAR_FESTIVALS.put("05-05", "端午节");
        LUNAR_FESTIVALS.put("07-07", "七夕");
        LUNAR_FESTIVALS.put("08-15", "中秋节");
        LUNAR_FESTIVALS.put("09-09", "重阳节");
        LUNAR_FESTIVALS.put("12-08", "腊八节");
        LUNAR_FESTIVALS.put("12-23", "小年");

        SOLAR_FESTIVALS.put("01-01", "元旦");
        SOLAR_FESTIVALS.put("05-01", "劳动节");
        SOLAR_FESTIVALS.put("06-01", "儿童节");
        SOLAR_FESTIVALS.put("10-01", "国庆节");
        SOLAR_FESTIVALS.put("12-25", "圣诞节");
    }

    // 二十四节气名称（自小寒起，每月两个）
    private static final String[] SOLAR_TERMS = {
        "小寒", "大寒", "立春", "雨水", "惊蛰", "春分",
        "清明", "谷雨", "立夏", "小满", "芒种", "夏至",
        "小暑", "大暑", "立秋", "处暑", "白露", "秋分",
        "寒露", "霜降", "立冬", "小雪", "大雪", "冬至"
    };
    // 21 世纪节气常数 C
    private static final double[] TERM_C21 = {
        5.4055, 20.12, 3.87, 18.73, 5.63, 20.646, 4.81, 20.1, 5.52, 21.04, 5.678, 21.37,
        7.108, 22.83, 7.5, 23.13, 7.646, 23.042, 8.318, 23.438, 7.438, 22.36, 7.18, 21.94
    };
    // 20 世纪节气常数 C
    private static final double[] TERM_C20 = {
        6.11, 20.84, 4.6295, 19.46, 6.3826, 21.4155, 5.59, 20.888, 6.318, 21.86, 6.5, 22.20,
        7.928, 23.65, 8.35, 23.95, 8.44, 23.822, 9.098, 24.218, 8.218, 23.08, 7.9, 22.60
    };

    private static int leapMonth(int year) {
        return LUNAR_DATA[year - 1900] & 0xf;
    }

    private static int leapMonthDays(int year) {
        if (leapMonth(year) == 0) {
            return 0;
        }
        return (LUNAR_DATA[year - 1900] & 0x10000) != 0 ? 30 : 29;
    }

    private static int monthDays(int year, int month) {
        return (LUNAR_DATA[year - 1900] & (0x10000 >> month)) != 0 ? 30 : 29;
    }

    private static int yearDays(int year) {
        int sum = 348;
        for (int i = 0x8000; i > 0x8; i >>= 1) {
            if ((LUNAR_DATA[year - 1900] & i) != 0) {
                sum++;
            }
        }
        return sum + leapMonthDays(year);
    }

    /**
     * 公历转农历（表范围 1900-01-31 ~ 2049-12-31；越界时退化为公历值以免 UI 崩溃）
     */
    public static LunarDate solarToLunar(LocalDate solarDate) {
        int year = solarDate.getYear();
        if (year < 1900 || year > 2049) {
            return new LunarDate(year, solarDate.getMonthValue(), solarDate.getDayOfMonth(), false);
        }
        long offset = ChronoUnit.DAYS.between(LocalDate.of(1900, 1, 31), solarDate);
        if (offset < 0) {
            return new LunarDate(year, solarDate.getMonthValue(), solarDate.getDayOfMonth(), false);
        }

        int lunarYear = 1900;
        int daysInYear;
        while (lunarYear < 2050 && offset >= (daysInYear = yearDays(lunarYear))) {
            offset -= daysInYear;
            lunarYear++;
        }

        int leap = leapMonth(lunarYear);
        boolean isLeap = false;
        int lunarMonth = 1;
        for (; lunarMonth <= 12; lunarMonth++) {
            int days = monthDays(lunarYear, lunarMonth);
            if (offset < days) {
                break;
            }
            offset -= days;
            // 闰月紧跟同月序的平月之后
            if (lunarMonth == leap) {
                days = leapMonthDays(lunarYear);
                if (offset < days) {
                    isLeap = true;
                    break;
                }
                offset -= days;
            }
        }
        if (lunarMonth > 12) {
            lunarMonth = 12;
        }
        return new LunarDate(lunarYear, lunarMonth, (int) offset + 1, isLeap);
    }

    /**
     * 完整农历字符串，如"乙巳年格式省略：2026年十月廿四 (节日)"
     */
    public static String getLunarDateString(LocalDate solarDate) {
        LunarDate lunarDate = solarToLunar(solarDate);
        StringBuilder sb = new StringBuilder();
        sb.append(lunarDate.getYear()).append("年");
        if (lunarDate.isLeap()) {
            sb.append("闰");
        }
        sb.append(LUNAR_MONTH_NAMES[lunarDate.getMonth() - 1]);
        sb.append(LUNAR_DAY_NAMES[lunarDate.getDay() - 1]);
        String festival = getLunarFestival(lunarDate);
        if (festival != null) {
            sb.append(" (").append(festival).append(")");
        }
        return sb.toString();
    }

    /**
     * 简化农历字符串（月+日），如"十月廿四"；初一显示月名
     */
    public static String getSimplifiedLunarDateString(LocalDate solarDate) {
        LunarDate lunarDate = solarToLunar(solarDate);
        StringBuilder sb = new StringBuilder();
        if (lunarDate.isLeap()) {
            sb.append("闰");
        }
        sb.append(LUNAR_MONTH_NAMES[lunarDate.getMonth() - 1]);
        if (lunarDate.getDay() != 1) {
            sb.append(LUNAR_DAY_NAMES[lunarDate.getDay() - 1]);
        }
        return sb.toString();
    }

    /**
     * 月历单元格副标签：公历节日 > 农历节日 > 节气 > 农历日（初一显示月名）
     */
    public static String getCellLabel(LocalDate solarDate) {
        String solarFestival = SOLAR_FESTIVALS.get(
                String.format("%02d-%02d", solarDate.getMonthValue(), solarDate.getDayOfMonth()));
        if (solarFestival != null) {
            return solarFestival;
        }
        LunarDate lunarDate = solarToLunar(solarDate);
        String lunarFestival = getLunarFestival(lunarDate);
        if (lunarFestival != null) {
            return lunarFestival;
        }
        String term = getSolarTerm(solarDate);
        if (term != null) {
            return term;
        }
        if (lunarDate.getDay() == 1) {
            return (lunarDate.isLeap() ? "闰" : "") + LUNAR_MONTH_NAMES[lunarDate.getMonth() - 1];
        }
        return LUNAR_DAY_NAMES[lunarDate.getDay() - 1];
    }

    public static String getLunarFestival(LunarDate lunarDate) {
        String key = String.format("%02d-%02d", lunarDate.getMonth(), lunarDate.getDay());
        return LUNAR_FESTIVALS.get(key);
    }

    public static String getLunarFestival(LocalDate solarDate) {
        return getLunarFestival(solarToLunar(solarDate));
    }

    /**
     * 二十四节气（寿星公式：日 = [Y*0.2422 + C] - [Y/4]；个别年份可能偏差 1 天）
     */
    public static String getSolarTerm(LocalDate date) {
        int year = date.getYear();
        if (year < 1900 || year > 2099) {
            return null;
        }
        double[] c = year >= 2000 ? TERM_C21 : TERM_C20;
        int y = year >= 2000 ? year - 2000 : year - 1900;
        int m = date.getMonthValue();
        for (int k = 0; k < 2; k++) {
            int idx = (m - 1) * 2 + k;
            int day = (int) (y * 0.2422 + c[idx]) - (int) (y / 4);
            if (day == date.getDayOfMonth()) {
                return SOLAR_TERMS[idx];
            }
        }
        return null;
    }

    /**
     * 农历日期类
     */
    public static class LunarDate {
        private final int year;
        private final int month;
        private final int day;
        private final boolean isLeap;

        public LunarDate(int year, int month, int day, boolean isLeap) {
            this.year = year;
            this.month = month;
            this.day = day;
            this.isLeap = isLeap;
        }

        public int getYear() {
            return year;
        }

        public int getMonth() {
            return month;
        }

        public int getDay() {
            return day;
        }

        public boolean isLeap() {
            return isLeap;
        }
    }
}
