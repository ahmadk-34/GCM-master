package common;

import java.io.Serial;
import java.io.Serializable;

/**
 * Response payload for LOGIN requests.
 */
public class LoginResponse implements Serializable {
    @Serial private static final long serialVersionUID = 2L;

    private final boolean success;
    private final int userId;
    private final String username;
    private final String email;
    private final String role;
    private final String message;

    public LoginResponse(boolean success, int userId, String username,
                         String email, String role, String message) {
        this.success = success;
        this.userId = userId;
        this.username = username;
        this.email = email;
        this.role = role;
        this.message = message;
    }

    /** Failure response */
    public static LoginResponse fail(String message) {
        return new LoginResponse(false, -1, null, null, null, message);
    }

    public boolean isSuccess() { return success; }
    public int getUserId()     { return userId; }
    public String getUsername() { return username; }
    public String getEmail()   { return email; }
    public String getRole()    { return role; }
    public String getMessage() { return message; }
}
