package com.schoolmanagement.timetable.infrastructure.pdf;

import com.schoolmanagement.timetable.application.dto.response.TimetableGridResponse;
import com.schoolmanagement.timetable.application.port.TimetablePdfPort;
import com.schoolmanagement.shared.pdf.HtmlPdfRenderer;
import org.springframework.stereotype.Component;

import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Timetable grid PDF (A4 landscape) through the shared HTML-to-PDF renderer. */
@Component
class OpenHtmlTimetablePdf implements TimetablePdfPort {

    private static final String[] DAYS = {"", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"};
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private final HtmlPdfRenderer renderer;

    OpenHtmlTimetablePdf(HtmlPdfRenderer renderer) {
        this.renderer = renderer;
    }

    /** A row of the printed grid: one text per day column ("" for free periods). */
    public record PrintRow(String name, String time, boolean breakPeriod, List<List<String>> cells) {
    }

    @Override
    public byte[] render(String schoolName, TimetableGridResponse grid) {
        Map<String, List<TimetableGridResponse.Cell>> byKey = new HashMap<>();
        grid.cells().forEach(c -> byKey.computeIfAbsent(c.dayOfWeek() + ":" + c.periodId(), k -> new java.util.ArrayList<>()).add(c));
        List<PrintRow> rows = grid.rows().stream().map(row -> new PrintRow(row.name(),
                TIME.format(row.startTime()) + "–" + TIME.format(row.endTime()), row.breakPeriod(),
                grid.days().stream().map(day -> describe(byKey.getOrDefault(day + ":" + row.periodId(), List.of()), grid.view()))
                        .toList())).toList();
        Map<String, Object> variables = new HashMap<>();
        variables.put("schoolName", schoolName);
        variables.put("title", grid.title());
        variables.put("version", grid.versionName() + " (" + grid.versionStatus() + ")");
        variables.put("days", grid.days().stream().map(d -> DAYS[d]).toList());
        variables.put("rows", rows);
        return renderer.render("timetable", variables);
    }

    /** What a cell shows depends on the view: a class sees subject + teacher, a teacher sees subject + class ... */
    private static List<String> describe(List<TimetableGridResponse.Cell> cells, String view) {
        return cells.stream().map(c -> switch (view) {
            case "TEACHER" -> c.subjectCode() + " · " + c.className() + (c.roomName() == null ? "" : " · " + c.roomName());
            case "ROOM" -> c.subjectCode() + " · " + c.className() + " · " + nullToEmpty(c.teacherName());
            default -> c.subjectName() + " · " + nullToEmpty(c.teacherName()) + (c.roomName() == null ? "" : " · " + c.roomName());
        }).toList();
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

}
