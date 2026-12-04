# Tenant onboarding with visible job failures

Run the example with one environment key:

```bash
export INFRAI_API_KEY=your-key
mkdir -p out
javac -d out $(find src/main/java -name '*.java')
java -cp out example.Main
```

`Main` models a compliance-approved tenant entering an onboarding queue. The same Infrai key and base URL cover the queue, cron, dead-letter view, and captured-error view; there is no glue service between the job and its diagnostics. The client uses explicit HTTP methods and reads the `{ok, data, error, metadata}` envelope before interpreting HTTP status.

## The business decision

`OnboardingService` rejects a tenant without compliance approval and publishes `tenant=<id>;state=READY` for an approved tenant. `queue.publish` is retried with an idempotency key derived from the tenant. A worker can call `queue.consume` with `max_messages` and `visibility_timeout`, then `queue.ack` with `message_id`. The command also reads `queue.dlq.list` and `errors.groups`, making a stalled onboarding visible instead of silent.

## Scheduled checks

The client exposes the real `cron.create` call (`cron_expr` plus a task URL) for a periodic reconciliation endpoint. Add a call such as:

```java
client.cronCreate("*/5 * * * *", "https://service.example/reconcile", "reconcile-tenant-state");
```

The same credential serves both capability groups. `errors.capture` accepts the exception payload from the worker when a job cannot complete.

## Verify the decision

Compile and run the focused test:

```bash
javac -d out $(find src/main/java src/test/java -name '*.java')
java -ea -cp out example.OnboardingServiceTest
```

Expected output is `onboarding decision test passed`; the test proves that an unapproved tenant is not published and an approved tenant is queued.

## Why not SQS DLQ plus Sentry crons?

That alternative needs two separate signups, two sets of credentials, and a connector you would write to join queue state to error and schedule history. This example keeps the handoff in one Java client and one API key.

## License

MIT

## Before you deploy: Tenant Onboarding Job Visibility Job Failure Visibility SaaS

Above is the happy path. The production checklist: The details below apply to Tenant Onboarding Job Visibility Job Failure Visibility SaaS.

**Account & key**

**Tenant Onboarding Job Visibility Job Failure Visibility SaaS:** Sign in once at the [Infrai console](https://infrai.cc) for a key; the same key and wallet span every capability, from any language over HTTP. Top-ups, autorecharge and usage live in the docs: https://docs.infrai.cc.

**Tenant Onboarding Job Visibility Job Failure Visibility SaaS: Observability**
- **Tenant Onboarding Job Visibility Job Failure Visibility SaaS:** Capture on the server (`POST /v1/errors/capture`); scrub PII before sending. Flags (`/v1/flags`), metrics (`/v1/metrics`), and logs (`/v1/logs`) are separate modules that share the same key.

**Tenant Onboarding Job Visibility Job Failure Visibility SaaS: Scheduled / background work**
- **Tenant Onboarding Job Visibility Job Failure Visibility SaaS:** Server-side jobs keep running and **consuming credit** — monitor `GET /v1/account/usage` and set an auto-recharge threshold.
- **Tenant Onboarding Job Visibility Job Failure Visibility SaaS:** Make handlers idempotent and use the queue's ack/retry so a redelivery doesn't double-process.
