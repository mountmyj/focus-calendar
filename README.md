# 专注器（focus-calendar）

Windows 11 风格的深色 Java Swing 日历，带沉浸式专注计时器。纯标准库，无第三方依赖。

## 功能

- **月视图**：周一起始，公历日 + 农历/节气/节日副标签，今日蓝色圆标，事件色点；标题行翻月。
- **农历**：1900–2049 标准压缩表（含闰月），二十四节气用寿星公式推算，公历/农历节日表。
- **日 / 周时间轴**：固定表头、内部滚动、当前时间红线、全天事件带、重叠事件并列车道。
- **事件 CRUD**：深色事件表单，标题/地点/颜色/全天/开始结束/描述/提醒；右键菜单可编辑、删除、查看详情。
- **重复规则**：每天/每周/每月/每年，间隔、按次数或按日期结束；月重复以起始日为锚点（1/31 → 2/28 → 3/31）。
- **提醒**：多提醒、自定义提前时间；深色非模态通知，支持稍后提醒；snooze 会回写并参与下一次触发判断。
- **专注模式**：5–240 分钟步进（5 分钟），开始/暂停/继续/结束/返回日程；墙钟计时，关闭应用后恢复；到点完成提示。
- **持久化**：`events.ser` + `events.txt` 备份、`triggered_reminders.ser`、`focus.properties`。

## 构建与运行

要求 JDK 17+（本机用 Temurin 24 验证）。

```bat
run.bat
```

`run.bat` 每次启动都会重新编译，避免旧 class。

手动构建：

```powershell
javac -encoding UTF-8 -d out calendar\Main.java calendar\model\*.java calendar\service\*.java calendar\ui\*.java calendar\utils\*.java
java -cp out calendar.Main
```

Linux/macOS：

```bash
javac -encoding UTF-8 -d out $(find calendar -name "*.java")
java -cp out calendar.Main
```

运行目录会生成 `events.ser`、`events.txt`、`triggered_reminders.ser`、`focus.properties`、`calendar.log`，均已 gitignore。

## 目录

```
calendar/
  Main.java
  model/      Event、Reminder、RecurrenceRule
  service/    CalendarService、ReminderService、StorageService
  ui/         MainFrame、MonthCalendar、TimelinePanel、EventDialog、FocusPanel、FocusView、FocusSession、Dialogs、Theme…
  utils/      DateTimeUtils、LunarUtils、Logger
out/          编译输出
```

## 架构

```mermaid
flowchart LR
  Main[Main 启动] --> UI[UI 层]
  UI --> Service[Service 层]
  Service --> Model[Model 层]
  Service --> Data[(本地持久化)]
```

- `UI`：月历、日/周时间轴、事件表单、专注视图。
- `Service`：事件查询、提醒轮询、序列化。
- `Model`：事件、提醒、重复规则。
- `Data`：`events.ser` / `events.txt` / `focus.properties`。

## 已知限制

- 二十四节气采用通用公式，个别年份可能与权威发布相差 1 天；农历表覆盖 1900–2049。
- 提醒检查为每秒轮询，仅补发最近 1 分钟内到点的提醒；应用长时间关闭期间错过的提醒不会集中补发。
- 周视图 7 列下 3 条并发日程较窄（约 28px/条），标题会截断；功能与 tooltip 正常，后续可改为“前 2 条 + N”。
- 保留 Windows 原生浅色标题栏，未做无边框自绘标题栏。

## 最近更新（2026-12-02）

- 专注分钟边界：5/240 时对应按钮禁用，已用真实鼠标点击验证；停止→取消、完成弹窗鼠标关闭均验证。
- 右键菜单此前是系统白底、文字几乎不可见；改为 Basic UI 深色菜单，并在右键时选中鼠标所在行（否则“删除”会提示未选择）。
- 稍后提醒此前只在内存改 `snoozeUntil`，且触发判断只看原始提醒时间，snooze 后永远不会再响；现以 snooze 时间参与触发判断，并在 snooze/关闭时回写 `events.ser`。
- 移除 FocusPanel / EventDialog 的临时调试输出。
- 按日期结束、occurrence 编辑/删除已做 UI 验证。

## License

MIT
