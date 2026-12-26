package com.project.docusphere;

import com.project.docusphere.model.CaregiverAlertLog;
import com.project.docusphere.model.CaregiverContact;
import com.project.docusphere.model.User;
import com.project.docusphere.repository.CaregiverAlertLogRepository;
import com.project.docusphere.service.caregiver.CaregiverAlertService;
import com.project.docusphere.service.caregiver.CaregiverNotificationProvider;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class CaregiverAlertServiceTest {
    @Test void enforcesContactConsentDeduplicationAndHonestSimulationStatus() {
        CaregiverAlertLogRepository repo = Mockito.mock(CaregiverAlertLogRepository.class);
        CaregiverNotificationProvider provider = Mockito.mock(CaregiverNotificationProvider.class);
        CaregiverAlertService service = new CaregiverAlertService(repo, provider);
        User user = new User("alice", "alice@example.test", "hash", "Alice Test", "ROLE_USER");

        assertEquals("NOT_CONFIGURED", service.triggerAlert(user, null, "Missed Dose", "evt-1").get("deliveryStatus"));
        assertEquals("BLOCKED_NO_CONSENT", service.triggerAlert(user, new CaregiverContact(user, "Guardian", "555-0100", "g@example.test", false), "Missed Dose", "evt-2").get("deliveryStatus"));

        CaregiverContact contact = new CaregiverContact(user, "Guardian", "555-0100", "g@example.test", true);
        when(repo.existsByUserAndEventKeyAndCreatedAtAfter(eq(user), eq("evt-dup"), any())).thenReturn(true);
        assertEquals("SKIPPED_DUPLICATE", service.triggerAlert(user, contact, "Missed Dose", "evt-dup").get("deliveryStatus"));
        verify(provider, never()).dispatch(any(), any(), any());

        when(repo.existsByUserAndEventKeyAndCreatedAtAfter(eq(user), eq("evt-ok"), any())).thenReturn(false);
        when(provider.providerName()).thenReturn("console-simulator");
        when(provider.dispatch(any(), any(), any())).thenReturn(new CaregiverNotificationProvider.DispatchResult(true, true, "SIMULATED", "console-simulator", "safe", null));
        when(repo.save(any(CaregiverAlertLog.class))).thenAnswer(inv -> inv.getArgument(0));
        Map<String, Object> ok = service.triggerAlert(user, contact, "Missed Dose", "evt-ok");
        assertEquals("SIMULATED", ok.get("deliveryStatus"));
        assertTrue(String.valueOf(ok.get("message")).contains("NO external SMS or email"));

        when(provider.dispatch(any(), any(), any())).thenThrow(new RuntimeException("SMTP down"));
        when(repo.existsByUserAndEventKeyAndCreatedAtAfter(eq(user), eq("evt-fail"), any())).thenReturn(false);
        assertEquals("FAILED", service.triggerAlert(user, contact, "Missed Dose", "evt-fail").get("deliveryStatus"));
    }
}
