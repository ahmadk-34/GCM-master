package common;

import java.io.Serial;
import java.io.Serializable;

/**
 * §10 — Immediate outcome after submitting a support ticket (bot reply + queue state).
 */
public class ServiceRequestResult implements Serializable {
    @Serial private static final long serialVersionUID = 1L;

    private int requestId;
    private String status;
    private String botResponse;
    private boolean escalatedToHuman;

    public ServiceRequestResult() {}

    public ServiceRequestResult(int requestId, String status, String botResponse, boolean escalatedToHuman) {
        this.requestId = requestId;
        this.status = status;
        this.botResponse = botResponse;
        this.escalatedToHuman = escalatedToHuman;
    }

    public int getRequestId()              { return requestId; }
    public String getStatus()               { return status; }
    public String getBotResponse()          { return botResponse; }
    public boolean isEscalatedToHuman()     { return escalatedToHuman; }

    public void setRequestId(int requestId)               { this.requestId = requestId; }
    public void setStatus(String status)                { this.status = status; }
    public void setBotResponse(String botResponse)      { this.botResponse = botResponse; }
    public void setEscalatedToHuman(boolean escalated) { this.escalatedToHuman = escalated; }
}
