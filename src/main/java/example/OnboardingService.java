package example;

public final class OnboardingService {
    private final InfraiClient infrai;
    public OnboardingService(InfraiClient infrai) { this.infrai = infrai; }

    public String onboard(String tenantId, boolean complianceApproved) throws Exception {
        if (!complianceApproved) return "REJECTED_COMPLIANCE";
        String payload = "tenant=" + tenantId + ";state=READY";
        infrai.queuePublish("tenant-onboarding", payload, "tenant-" + tenantId);
        return "QUEUED";
    }
}
