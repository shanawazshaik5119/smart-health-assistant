package com.project.docusphere.service.caregiver;

import com.project.docusphere.model.CaregiverContact;

public interface CaregiverNotificationProvider {
    record DispatchResult(boolean success, boolean simulated, String status, String provider, String summary, String errorMessage) {}
    String providerName();
    DispatchResult dispatch(CaregiverContact contact, String alertType, String safeSummary);
}
