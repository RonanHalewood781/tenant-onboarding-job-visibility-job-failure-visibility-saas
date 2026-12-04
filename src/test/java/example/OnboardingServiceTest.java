package example;

public final class OnboardingServiceTest {
    public static void main(String[] args) throws Exception {
        FakeClient fake = new FakeClient();
        OnboardingService service = new OnboardingService(fake);
        assert "REJECTED_COMPLIANCE".equals(service.onboard("t-1", false));
        assert fake.published == 0;
        assert "QUEUED".equals(service.onboard("t-2", true));
        assert fake.published == 1;
        System.out.println("onboarding decision test passed");
    }
    static final class FakeClient extends InfraiClient {
        int published;
        FakeClient() { super("http://localhost", "test"); }
        @Override public String queuePublish(String queue, String payload, String key) { published++; return "{\"ok\":true}"; }
    }
}
