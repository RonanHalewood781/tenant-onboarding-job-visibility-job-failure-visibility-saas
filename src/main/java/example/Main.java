package example;

public final class Main {
    public static void main(String[] args) throws Exception {
        String key = System.getenv("INFRAI_API_KEY");
        if (key == null || key.isBlank()) throw new IllegalStateException("Set INFRAI_API_KEY");
        InfraiClient client = new InfraiClient("https://api.infrai.cc", key);
        OnboardingService service = new OnboardingService(client);
        System.out.println(service.onboard("tenant-demo", true));
        System.out.println(client.queueConsume("tenant-onboarding", 10, 60));
        System.out.println(client.dlq("tenant-onboarding"));
        System.out.println(client.errorGroups());
    }
}
