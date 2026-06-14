package server.control;

import common.InputValidation;
import common.LoginResponse;
import jakarta.persistence.EntityManager;
import ocsf.server.ConnectionToClient;
import server.JPAUtil;
import server.UserRepository;
import server.CustomerRepository;
import server.entity.UserEntity;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Login, logout, register customer, and track TCP sessions: at most one live connection per user id (new login kicks the old).
 * Maps each {@link ConnectionToClient} to role and user id for handlers that omit userId in the payload.
 */
public class AuthController {

    private final UserRepository userRepo = new UserRepository();
    private final CustomerRepository customerRepo = new CustomerRepository();

    /** userId {@literal ->} the single active {@link ConnectionToClient} for that account. */
    private final Map<Integer, ConnectionToClient> activeSessions = new ConcurrentHashMap<>();

    /** Reverse lookup: ConnectionToClient -> role string */
    private final Map<ConnectionToClient, String> clientRoles = new ConcurrentHashMap<>();

    /** Reverse lookup: ConnectionToClient -> user id (for access control without repeating userId in every request) */
    private final Map<ConnectionToClient, Integer> clientUserIds = new ConcurrentHashMap<>();

    public LoginResponse login(String email, String password, ConnectionToClient client) {
        EntityManager em = JPAUtil.createEntityManager();
        try {
            UserEntity u = userRepo.findByEmail(em, email);
            if (u == null) {
                // Also try by username
                u = userRepo.findByUsername(em, email);
            }

            if (u == null) return LoginResponse.fail("Wrong email/username or password");
            if (!password.equals(u.getPassword()))
                return LoginResponse.fail("Wrong email/username or password");

            // Same TCP connection logging in again (or switching account): drop old binding first
            clearSessionForConnection(client);

            // Last login wins: if this user already has a session, unbind it and close that socket
            // asynchronously (must not call ConnectionToClient.close() while holding the server's
            // global message lock — it synchronizes on the same monitor and would deadlock).
            ConnectionToClient previous = activeSessions.remove(u.getId());
            if (previous != null && previous != client) {
                clientRoles.remove(previous);
                clientUserIds.remove(previous);
                System.out.println("[AUTH] Single-session policy: user " + u.getId()
                        + " logged in from a new client; previous TCP session is closing.");
                Thread.ofVirtual().start(() -> {
                    try {
                        previous.close();
                    } catch (IOException ignored) {
                    }
                });
            }

            activeSessions.put(u.getId(), client);
            clientRoles.put(client, u.getRole());
            clientUserIds.put(client, u.getId());

            if ("CUSTOMER".equals(u.getRole())) {
                customerRepo.ensureCustomerRecordForUser(u.getId(), "Not specified");
            }

            return new LoginResponse(true, u.getId(), u.getUsername(),
                    u.getEmail(), u.getRole(), "OK");
        } finally {
            em.close();
        }
    }

    public void logout(int userId) {
        ConnectionToClient c = activeSessions.remove(userId);
        if (c != null) {
            clientRoles.remove(c);
            clientUserIds.remove(c);
        }
    }

    private void clearSessionForConnection(ConnectionToClient client) {
        activeSessions.entrySet().removeIf(entry -> entry.getValue().equals(client));
        clientRoles.remove(client);
        clientUserIds.remove(client);
    }

    /** Called when a client disconnects (removes their session) */
    public void clientDisconnected(ConnectionToClient client) {
        clearSessionForConnection(client);
    }

    /** Returns the role of a connected client, or null if not authenticated */
    public String getRoleForClient(ConnectionToClient client) {
        return clientRoles.get(client);
    }

    /** Logged-in user id for this connection, or null */
    public Integer getUserIdForClient(ConnectionToClient client) {
        return clientUserIds.get(client);
    }

    public String registerCustomer(String username, String password, String firstName,
                                   String lastName, String email, String phone,
                                   String paymentTerms) {
        if (paymentTerms == null || paymentTerms.isBlank()) {
            return "ERROR: Payment terms are required (e.g. credit card, invoice, prepaid)";
        }
        String emailErr = InputValidation.validateEmail(email);
        if (emailErr != null) return "ERROR: " + emailErr;
        String phoneErr = InputValidation.validatePhone(phone, true);
        if (phoneErr != null) return "ERROR: " + phoneErr;
        try {
            int userId = customerRepo.registerCustomer(username.trim(), password, firstName.trim(),
                    lastName.trim(), email.trim(), phone != null ? phone.trim() : "",
                    paymentTerms.trim());
            return "OK:" + userId;
        } catch (Exception e) {
            if (e.getMessage() != null && e.getMessage().contains("Duplicate"))
                return "ERROR: Username or email already exists";
            return "ERROR: " + e.getMessage();
        }
    }

    public boolean isLoggedIn(int userId) {
        return activeSessions.containsKey(userId);
    }
}
