package common;

import java.io.Serial;
import java.io.Serializable;

/**
 * Every server reply is serialized as one of these: {@link #getRequestType()} echoes the {@link MessageType} being answered,
 * {@link #isSuccess()} separates OK vs error, {@link #getMessage()} is human-readable text, and {@link #getData()} holds the
 * typed payload (lists, {@link LoginResponse}, primitives) deserialized on the client via {@link #getDataAs()}.
 */
public class ServerResponse implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private final MessageType requestType;
    private final boolean success;
    private final String message;
    private final Object data;   // actual payload (List<City>, LoginResponse, etc.)

    public ServerResponse(MessageType requestType, boolean success, String message, Object data) {
        this.requestType = requestType;
        this.success = success;
        this.message = message;
        this.data = data;
    }

    /* ── convenience factories ── */

    public static ServerResponse ok(MessageType type, Object data) {
        return new ServerResponse(type, true, "OK", data);
    }

    public static ServerResponse ok(MessageType type, String message, Object data) {
        return new ServerResponse(type, true, message, data);
    }

    public static ServerResponse error(MessageType type, String message) {
        return new ServerResponse(type, false, message, null);
    }

    /* ── getters ── */

    public MessageType getRequestType() { return requestType; }
    public boolean isSuccess()          { return success; }
    public String getMessage()          { return message; }
    public Object getData()             { return data; }

    @SuppressWarnings("unchecked")
    public <T> T getDataAs() {
        return (T) data;
    }

    @Override
    public String toString() {
        return "ServerResponse{" + requestType + ", success=" + success + ", msg=" + message + '}';
    }
}
