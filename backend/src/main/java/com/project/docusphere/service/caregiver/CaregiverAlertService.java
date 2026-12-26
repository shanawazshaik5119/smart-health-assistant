package com.project.docusphere.service.caregiver;

import com.project.docusphere.model.CaregiverAlertLog;
import com.project.docusphere.model.CaregiverContact;
import com.project.docusphere.model.User;
import com.project.docusphere.repository.CaregiverAlertLogRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class CaregiverAlertService {

    private final CaregiverAlertLogRepository alertLogRepository;
    private final CaregiverNotificationProvider notificationProvider;

    @Value("${caregiver.notification.provider:console}")
    private String configuredProvider = "console";

    @Value("${caregiver.notification.cooldown-minutes:30}")
    private int cooldownMinutes = 30;

    public CaregiverAlertService(CaregiverAlertLogRepository alertLogRepository,
                                 CaregiverNotificationProvider notificationProvider) {
        this.alertLogRepository = alertLogRepository;
        this.notificationProvider = notificationProvider;
    }

    @Transactional
    public Map<String, Object> triggerAlert(User user, CaregiverContact contact, String alertType, String eventKey) {
        String normalizedType = (alertType == null || alertType.isBlank()) ? "Missed Dose Notification" : alertType.trim();
        if (normalizedType.length() > 80) normalizedType = normalizedType.substring(0, 80);
        String effectiveKey = (eventKey == null || eventKey.isBlank())
                ? normalizedType.toLowerCase().replaceAll("[^a-z0-9]+", "-")
                : eventKey.trim();

        Map<String, Object> res = new LinkedHashMap<>();
        if (contact == null || contact.getName() == null || contact.getName().isBlank()) {
            res.put("success", false); res.put("simulated", false); res.put("deliveryStatus", "NOT_CONFIGURED");
            res.put("message", "No caregiver contact configured. Please add caregiver details first.");
            return res;
        }
        if (!Boolean.TRUE.equals(contact.getNotifyOnMissedDose())) {
            res.put("success", false); res.put("simulated", false); res.put("deliveryStatus", "BLOCKED_NO_CONSENT");
            res.put("message", "Caregiver notifications are disabled by patient consent setting.");
            return res;
        }
        if ("disabled".equalsIgnoreCase(configuredProvider)) {
            res.put("success", false); res.put("simulated", false); res.put("deliveryStatus", "DISABLED");
            res.put("message", "Caregiver notification provider is disabled in server configuration.");
            return res;
        }
        LocalDateTime cutoff = LocalDateTime.now().minusMinutes(Math.max(1, cooldownMinutes));
        if (alertLogRepository.existsByUserAndEventKeyAndCreatedAtAfter(user, effectiveKey, cutoff)) {
            res.put("success", false); res.put("simulated", true); res.put("deliveryStatus", "SKIPPED_DUPLICATE");
            res.put("message", "Duplicate alert suppressed: a similar alert was already recorded within the last " + cooldownMinutes + " minutes.");
            return res;
        }
        String safeSummary = "Smart Health Companion alert (" + normalizedType + ") prepared for caregiver " + contact.getName() + ".";
        CaregiverNotificationProvider.DispatchResult dispatch;
        try {
            dispatch = notificationProvider.dispatch(contact, normalizedType, safeSummary);
        } catch (Exception e) {
            dispatch = new CaregiverNotificationProvider.DispatchResult(
                    false, false, "FAILED", notificationProvider.providerName(), safeSummary, "Provider dispatch error");
        }
        CaregiverAlertLog logEntry = new CaregiverAlertLog();
        logEntry.setUser(user); logEntry.setCaregiverName(contact.getName()); logEntry.setAlertType(normalizedType);
        logEntry.setEventKey(effectiveKey); logEntry.setDeliveryStatus(dispatch.status()); logEntry.setSimulated(dispatch.simulated());
        logEntry.setProvider(dispatch.provider()); logEntry.setMessageSummary(dispatch.summary());
        logEntry.setErrorMessage(dispatch.errorMessage()); logEntry.setRetryCount(0);
        alertLogRepository.save(logEntry);

        res.put("success", dispatch.success()); res.put("simulated", dispatch.simulated());
        res.put("deliveryStatus", dispatch.status()); res.put("provider", dispatch.provider());
        res.put("alertLogId", logEntry.getId());
        res.put("message", dispatch.simulated()
                ? "Simulated alert recorded locally for " + contact.getName() + " (NO external SMS or email was sent). Type: " + normalizedType
                : dispatch.success()
                    ? "Alert delivered to " + contact.getName() + ". Type: " + normalizedType
                    : "Alert delivery failed. Please check provider configuration and retry.");
        return res;
    }

    @Transactional(readOnly = true)
    public List<CaregiverAlertLog> getAlertHistory(User user) {
        return alertLogRepository.findTop50ByUserOrderByCreatedAtDesc(user);
    }
}
