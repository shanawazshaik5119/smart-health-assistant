package com.project.docusphere.service.adherence;

import com.project.docusphere.model.DoseLog;
import com.project.docusphere.model.Medication;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.*;
import java.time.format.DateTimeParseException;
import java.util.*;

@Service
public class AdherenceService {

    private static final int MISSED_GRACE_MINUTES = 60;

    @Value("${app.timezone:UTC}")
    private String defaultTimezone = "UTC";

    private Clock clock = Clock.systemUTC();

    public void setClock(Clock clock) { this.clock = clock; }

    public ZoneId resolveZoneId(String requestedTimezone) {
        if (requestedTimezone != null && !requestedTimezone.isBlank()) {
            try { return ZoneId.of(requestedTimezone.trim()); }
            catch (DateTimeException ignored) {}
        }
        try { return ZoneId.of(defaultTimezone.trim()); }
        catch (DateTimeException ignored) { return ZoneId.of("UTC"); }
    }

    public LocalDate currentDate(ZoneId zoneId) { return ZonedDateTime.ofInstant(clock.instant(), zoneId).toLocalDate(); }
    public LocalTime currentTime(ZoneId zoneId) { return ZonedDateTime.ofInstant(clock.instant(), zoneId).toLocalTime(); }
    public boolean isAsNeeded(String freq) { return freq != null && freq.trim().equalsIgnoreCase("As needed"); }

    public int getScheduledDoseCount(String freq) {
        if (freq == null) return 1;
        return switch (freq.trim().toLowerCase(Locale.ROOT)) {
            case "as needed" -> 0;
            case "twice daily" -> 2;
            case "three times daily" -> 3;
            default -> 1;
        };
    }

    public List<LocalTime> getDoseSlotTimes(String baseTimeStr, int doseCount) {
        LocalTime base = parseTimeOrDefault(baseTimeStr, LocalTime.of(8, 0));
        if (doseCount <= 0) return List.of();
        if (doseCount == 1) return List.of(base);
        if (doseCount == 2) return List.of(base, base.plusHours(12));
        return List.of(base, base.plusHours(6), base.plusHours(12));
    }

    public Map<String, Object> buildTodaySchedule(List<Medication> meds, List<DoseLog> logsForToday, ZoneId zoneId) {
        LocalDate today = currentDate(zoneId);
        LocalTime nowTime = currentTime(zoneId);
        List<Map<String, Object>> schedule = new ArrayList<>();
        List<Map<String, Object>> prnList = new ArrayList<>();
        int totalDoses = 0, takenDoses = 0, missedDoses = 0;

        for (Medication m : meds) {
            if (isAsNeeded(m.getFrequency())) {
                boolean takenToday = logsForToday.stream().anyMatch(l -> sameMed(l, m) && Boolean.TRUE.equals(l.getTaken()));
                Map<String, Object> prnItem = new LinkedHashMap<>();
                prnItem.put("id", m.getId()); prnItem.put("name", m.getName()); prnItem.put("dosage", m.getDosage());
                prnItem.put("frequency", m.getFrequency()); prnItem.put("foodInstructions", m.getFoodInstructions());
                prnItem.put("asNeeded", true); prnItem.put("takenToday", takenToday);
                prnItem.put("doses", List.of(takenToday)); prnItem.put("statuses", List.of(takenToday ? "TAKEN" : "PRN"));
                prnList.add(prnItem);
                continue;
            }
            int count = getScheduledDoseCount(m.getFrequency());
            totalDoses += count;
            List<LocalTime> slotTimes = getDoseSlotTimes(m.getTimeSchedule(), count);
            List<Boolean> doses = new ArrayList<>();
            List<String> statuses = new ArrayList<>(), times = new ArrayList<>();
            boolean anyMissed = false;
            for (int i = 0; i < count; i++) {
                final int idx = i;
                boolean isTaken = logsForToday.stream().anyMatch(l -> sameMed(l, m) && Objects.equals(l.getDoseIndex(), idx) && Boolean.TRUE.equals(l.getTaken()));
                LocalTime slot = slotTimes.get(i);
                times.add(slot.toString());
                doses.add(isTaken);
                if (isTaken) { takenDoses++; statuses.add("TAKEN"); }
                else if (nowTime.isAfter(slot.plusMinutes(MISSED_GRACE_MINUTES)) && slot.plusMinutes(MISSED_GRACE_MINUTES).isAfter(slot)) {
                    missedDoses++; anyMissed = true; statuses.add("MISSED");
                } else statuses.add("PENDING");
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", m.getId()); item.put("name", m.getName()); item.put("dosage", m.getDosage());
            item.put("frequency", m.getFrequency()); item.put("time", m.getTimeSchedule()); item.put("slotTimes", times);
            item.put("foodInstructions", m.getFoodInstructions()); item.put("asNeeded", false);
            item.put("doses", doses); item.put("statuses", statuses); item.put("anyMissed", anyMissed);
            item.put("allTaken", doses.stream().allMatch(Boolean::booleanValue));
            schedule.add(item);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("date", today.toString()); result.put("timezone", zoneId.getId()); result.put("reminderDelivery", "IN_APP_ONLY");
        result.put("totalDoses", totalDoses); result.put("takenDoses", takenDoses); result.put("missedDoses", missedDoses);
        result.put("adherencePercentage", totalDoses > 0 ? Math.round(((float) takenDoses / totalDoses) * 100f) : 0);
        result.put("schedule", schedule); result.put("asNeededMedications", prnList);
        return result;
    }

    public Map<String, Object> buildAdherenceHistory(List<Medication> meds, List<DoseLog> logsInRange, int days, ZoneId zoneId) {
        int windowDays = Math.min(Math.max(days, 1), 31);
        LocalDate today = currentDate(zoneId);
        int dailyScheduled = meds.stream().filter(m -> !isAsNeeded(m.getFrequency())).mapToInt(m -> getScheduledDoseCount(m.getFrequency())).sum();
        Map<String, Set<String>> takenByDate = new HashMap<>();
        for (DoseLog log : logsInRange) {
            if (Boolean.TRUE.equals(log.getTaken()) && log.getMedicationId() != null) {
                takenByDate.computeIfAbsent(log.getLogDate(), k -> new HashSet<>()).add(log.getMedicationId() + ":" + log.getDoseIndex());
            }
        }
        Set<Long> scheduledMedIds = new HashSet<>();
        for (Medication m : meds) if (!isAsNeeded(m.getFrequency()) && m.getId() != null) scheduledMedIds.add(m.getId());

        List<Map<String, Object>> dailyBreakdown = new ArrayList<>();
        int sumTaken = 0, sumTotal = 0;
        for (int offset = windowDays - 1; offset >= 0; offset--) {
            LocalDate day = today.minusDays(offset);
            String dayStr = day.toString();
            int dayTaken = 0;
            for (String key : takenByDate.getOrDefault(dayStr, Set.of())) {
                try { if (scheduledMedIds.contains(Long.parseLong(key.split(":")[0]))) dayTaken++; }
                catch (NumberFormatException ignored) {}
            }
            int cappedTaken = Math.min(dayTaken, dailyScheduled);
            sumTaken += cappedTaken; sumTotal += dailyScheduled;
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("date", dayStr); row.put("dayLabel", day.getDayOfWeek().name().substring(0, 3));
            row.put("totalDoses", dailyScheduled); row.put("takenDoses", cappedTaken);
            row.put("adherencePercentage", dailyScheduled > 0 ? Math.round(((float) cappedTaken / dailyScheduled) * 100f) : 0);
            dailyBreakdown.add(row);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("days", windowDays); result.put("timezone", zoneId.getId());
        result.put("overallPercentage", sumTotal > 0 ? Math.round(((float) sumTaken / sumTotal) * 100f) : 0);
        result.put("totalDoses", sumTotal); result.put("takenDoses", sumTaken); result.put("history", dailyBreakdown);
        return result;
    }

    private boolean sameMed(DoseLog log, Medication med) {
        return log.getMedicationId() != null && log.getMedicationId().equals(med.getId());
    }

    private LocalTime parseTimeOrDefault(String t, LocalTime fallback) {
        if (t == null || t.isBlank()) return fallback;
        try { return LocalTime.parse(t.trim()); }
        catch (DateTimeParseException e) { return fallback; }
    }
}
