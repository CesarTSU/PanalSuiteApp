
package com.panelsuite.users.controller;

import java.security.Principal;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.panelsuite.users.entity.User;
import com.panelsuite.users.service.UserService;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService service;

    public UserController(UserService service) {
        this.service = service;
    }

    public record UserResponse(
            String id,
            String username,
            String displayName,
            User.Role role,
            boolean active) {

        public static UserResponse from(User user) {
            return new UserResponse(
                    user.getId(),
                    user.getUsername(),
                    user.getDisplayName(),
                    user.getRole(),
                    user.isActive());
        }
    }

    public record CreateUserRequest(
            String username,
            String displayName,
            String password,
            User.Role role) {}

    public record RoleRequest(User.Role role) {}

    public record ActiveRequest(boolean active) {}

    @GetMapping("/me")
    public UserResponse getCurrentUser(Principal principal) {
        return UserResponse.from(
                service.getByUsername(principal.getName()));
    }

    @GetMapping
    public List<UserResponse> getAllUsers() {
        return service.getAllUsers()
                .stream()
                .map(UserResponse::from)
                .toList();
    }

    @GetMapping("/{id}")
    public UserResponse getUser(@PathVariable String id) {
        return UserResponse.from(service.getUserById(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse createUser(
            @RequestBody CreateUserRequest request) {

        return UserResponse.from(service.createUser(
                request.username(),
                request.displayName(),
                request.password(),
                request.role()));
    }

    @PatchMapping("/{id}/role")
    public UserResponse updateRole(
            @PathVariable String id,
            @RequestBody RoleRequest request,
            Principal principal) {

        return UserResponse.from(service.updateRole(
                id, request.role(), principal.getName()));
    }

    @PatchMapping("/{id}/active")
    public UserResponse updateActive(
            @PathVariable String id,
            @RequestBody ActiveRequest request,
            Principal principal) {

        return UserResponse.from(service.updateActive(
                id, request.active(), principal.getName()));
    }
}
