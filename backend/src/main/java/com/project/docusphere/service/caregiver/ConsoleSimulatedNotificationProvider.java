package com.project.docusphere.service.caregiver;

import com.project.docusphere.model.CaregiverContact;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class ConsoleSimulatedNotificationProvider implements CaregiverNotificationProvider {
    private static final Logger log = LoggerFactory.getLogger(ConsoleSimulatedNotificationProvider.class);

    @Override
    public String providerName() { return "console-simulator"; }

    @Override
    public DispatchResult dispatch(CaregiverContact contact, String alertType, String safeSummary) {
        log.info("Caregiver alert [SIMULATED] provider={} alertType={}", providerName(), alertType);
        return new DispatchResult(true, true, "SIMULATED", providerName(), safeSummary, null);
    }
}
