package example;

public final class InfraiException extends RuntimeException {
    public final int status;
    public InfraiException(String envelope, int status) { super(envelope); this.status = status; }
}
