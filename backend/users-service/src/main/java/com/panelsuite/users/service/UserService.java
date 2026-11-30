
package com.panelsuite.users.service;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.panelsuite.users.entity.User;
import com.panelsuite.users.repository.UserRepository;

@Service
public class UserService implements UserDetailsService {

    private final UserRepository repository;
    private final PasswordEncoder encoder;

    public UserService(UserRepository repository,
                       PasswordEncoder encoder) {
        this.repository = repository;
        this.encoder = encoder;
    }

    public List<User> getAllUsers() {
        return repository.findAll();
    }

    public User getUserById(String id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Usuario no encontrado"));
    }

    public User getByUsername(String username) {
        return repository.findByUsername(
                username.trim().toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Usuario no encontrado"));
    }

    @Override
    public UserDetails loadUserByUsername(String username) {
        User user = repository.findByUsername(
                username.trim().toLowerCase(Locale.ROOT))
                .orElseThrow(() ->
                        new UsernameNotFoundException("Usuario no encontrado"));

        return org.springframework.security.core.userdetails.User
                .withUsername(user.getUsername())
                .password(user.getPassword())
                .roles(user.getRole().name())
                .disabled(!user.isActive())
                .build();
    }

    @Transactional
    public User createUser(String username, String displayName,
                           String password, User.Role role) {

        if (username == null ||
                !username.trim().toLowerCase(Locale.ROOT)
                        .matches("[a-z0-9]{3,20}")) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Usuario invalido");
        }

        username = username.trim().toLowerCase(Locale.ROOT);

        if (repository.existsByUsername(username)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "El usuario ya existe");
        }

        if (password == null || password.length() < 7 ||
                password.getBytes(StandardCharsets.UTF_8).length > 72 ||
                role == null || displayName == null ||
                displayName.isBlank() || displayName.length() > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Datos invalidos");
        }

        User user = new User();
        user.setId("U-" + UUID.randomUUID());
        user.setUsername(username);
        user.setDisplayName(displayName);
        user.setPassword(encoder.encode(password));
        user.setRole(role);
        user.setActive(true);

        return repository.save(user);
    }

    @Transactional
    public User updateRole(String id, User.Role role, String actor) {
        User user = getUserById(id);

        if (user.getUsername().equals(actor)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "No puedes cambiar tu propio rol");
        }

        if (role == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Rol invalido");
        }

        user.setRole(role);
        return repository.save(user);
    }

    @Transactional
    public User updateActive(String id, boolean active, String actor) {
        User user = getUserById(id);

        if (user.getUsername().equals(actor)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "No puedes modificar tu propia cuenta");
        }

        user.setActive(active);
        return repository.save(user);
    }

    @Transactional
    public void seedUser(String id, String username,
                         String displayName, String password,
                         User.Role role) {

        if (!repository.existsById(id)
                && !repository.existsByUsername(username)) {

            User user = new User();
            user.setId(id);
            user.setUsername(username);
            user.setDisplayName(displayName);
            user.setPassword(encoder.encode(password));
            user.setRole(role);
            user.setActive(true);

            repository.save(user);
        }
    }
}