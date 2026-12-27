package com.schoolmanagement.timetable.application.port;

import com.schoolmanagement.timetable.application.dto.response.TimetableGridResponse;

/** Renders a timetable grid as a printable PDF. */
public interface TimetablePdfPort {

    byte[] render(String schoolName, TimetableGridResponse grid);
}
