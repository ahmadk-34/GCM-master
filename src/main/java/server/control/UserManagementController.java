package server.control;

import common.UserDTO;
import server.UserRepository;

import java.util.List;

/**
 * Company manager API: list users, read/update customer-like fields, register new customers.
 */
public class UserManagementController {

    private final UserRepository repo = new UserRepository();

    public List<UserDTO> getAllUsers() {
        return repo.getAllUsers();
    }

    public UserDTO getUser(int userId) {
        return repo.getUserById(userId);
    }

    public void updateUser(int userId, String firstName, String lastName,
                           String email, String phone, String role) {
        repo.updateUser(userId, firstName, lastName, email, phone, role);
    }

    public int addUser(String username, String password, String firstName, String lastName,
                       String email, String phone, String role, String employeeId) {
        return repo.addUser(username, password, firstName, lastName, email, phone, role, employeeId);
    }
}
