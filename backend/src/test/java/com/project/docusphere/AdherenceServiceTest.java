package com.project.docusphere;

import com.project.docusphere.model.DoseLog;
import com.project.docusphere.model.Medication;
import com.project.docusphere.service.adherence.AdherenceService;
import org.junit.jupiter.api.Test;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class AdherenceServiceTest {
    private Medication med(Long id, String name, String freq, String time) {
        Medication m = new Medication(); m.setId(id); m.setName(name); m.setDosage("500mg"); m.setFrequency(freq); m.setTimeSchedule(time); return m;
    }

    @Test @SuppressWarnings("unchecked")
    void excludesAsNeededFromDenominatorAndDetectsMissedDoses() {
        AdherenceService service = new AdherenceService();
        service.setClock(Clock.fixed(Instant.parse("2026-06-15T11:30:00Z"), ZoneId.of("UTC")));
        Medication m1 = med(1L, "Metformin", "Twice daily", "08:00");
        Medication m2 = med(2L, "Ibuprofen", "As needed", "08:00");
        Map<String, Object> result = service.buildTodaySchedule(List.of(m1, m2),
                List.of(new DoseLog(m1, null, "2026-06-15", 0, false), new DoseLog(m2, null, "2026-06-15", 0, true)), ZoneId.of("UTC"));
        assertEquals(2, result.get("totalDoses"));
        assertEquals(0, result.get("takenDoses"));
        assertEquals(1, result.get("missedDoses"));
        assertEquals(0, result.get("adherencePercentage"));
        assertEquals("IN_APP_ONLY", result.get("reminderDelivery"));
        List<Map<String, Object>> prn = (List<Map<String, Object>>) result.get("asNeededMedications");
        assertEquals(1, prn.size());
        assertEquals(true, prn.get(0).get("takenToday"));
    }

    @Test void respectsTimezoneAcrossDayBoundaryAndDst() {
        AdherenceService service = new AdherenceService();
        service.setClock(Clock.fixed(Instant.parse("2026-03-08T06:30:00Z"), ZoneId.of("UTC")));
        assertEquals("2026-03-08", service.currentDate(ZoneId.of("America/New_York")).toString());
        service.setClock(Clock.fixed(Instant.parse("2026-06-15T20:00:00Z"), ZoneId.of("UTC")));
        assertEquals("2026-06-15", service.currentDate(ZoneId.of("UTC")).toString());
        assertEquals("2026-06-16", service.currentDate(ZoneId.of("Asia/Kolkata")).toString());
    }

    @Test void calculatesSevenDayAdherenceCorrectlyAndCapsDuplicateOrOverlogged() {
        AdherenceService service = new AdherenceService();
        service.setClock(Clock.fixed(Instant.parse("2026-06-15T12:00:00Z"), ZoneId.of("UTC")));
        Medication m1 = med(1L, "Lisinopril", "Once daily", "08:00");
        Map<String, Object> hist = service.buildAdherenceHistory(List.of(m1), List.of(
                new DoseLog(m1, null, "2026-06-15", 0, true),
                new DoseLog(m1, null, "2026-06-14", 0, true),
                new DoseLog(m1, null, "2026-06-13", 0, true),
                new DoseLog(m1, null, "2026-06-13", 1, true),
                new DoseLog(m1, null, "2026-06-12", 0, false)), 7, ZoneId.of("UTC"));
        assertEquals(7, hist.get("totalDoses"));
        assertEquals(3, hist.get("takenDoses"));
        assertEquals(Math.round((3f / 7f) * 100f), hist.get("overallPercentage"));
        assertEquals(7, ((List<?>) hist.get("history")).size());
    }
}
