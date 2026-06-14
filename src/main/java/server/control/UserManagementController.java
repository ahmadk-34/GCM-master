package server.control;

import common.InputValidation;
import common.UserDTO;
import server.CustomerRepository;
import server.UserRepository;

import java.util.List;

/**
 * Company manager API: list users, read/update customer-like fields, register new customers.
 */
public class UserManagementController {

    private final UserRepository repo = new UserRepository();
    private final CustomerRepository customerRepo = new CustomerRepository();

    public List<UserDTO> getAllUsers() {
        return repo.getAllUsers();
    }

    public UserDTO getUser(int userId) {
        return repo.getUserById(userId);
    }

    public void updateUser(int userId, String firstName, String lastName,
                           String email, String phone, String role) {
        if ("CUSTOMER".equalsIgnoreCase(role != null ? role.trim() : "")) {
            validateContactFields(email, phone);
        }
        repo.updateUser(userId, firstName, lastName, email, phone, role);
    }

    public int addUser(String username, String password, String firstName, String lastName,
                       String email, String phone, String role, String employeeId) {
        if ("CUSTOMER".equalsIgnoreCase(role != null ? role.trim() : "")) {
            validateContactFields(email, phone);
        }
        int userId = repo.addUser(username, password, firstName, lastName, email, phone, role, employeeId);
        if ("CUSTOMER".equalsIgnoreCase(role != null ? role.trim() : "")) {
            customerRepo.ensureCustomerRecordForUser(userId, "Not specified");
        }
        return userId;
    }

    private static void validateContactFields(String email, String phone) {
        String emailErr = InputValidation.validateEmail(email);
        if (emailErr != null) throw new IllegalArgumentException(emailErr);
        String phoneErr = InputValidation.validatePhone(phone, true);
        if (phoneErr != null) throw new IllegalArgumentException(phoneErr);
    }
}
