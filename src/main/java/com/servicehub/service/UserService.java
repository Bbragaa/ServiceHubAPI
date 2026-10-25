package com.servicehub.service;

import com.servicehub.dto.UserRequest;
import com.servicehub.dto.UserResponse;
import com.servicehub.dto.UserUpdateRequest;
import com.servicehub.exception.BusinessException;
import com.servicehub.exception.ConflictException;
import com.servicehub.exception.ResourceNotFoundException;
import com.servicehub.model.User;
import com.servicehub.model.UserRole;
import com.servicehub.repository.ServiceOfferingRepository;
import com.servicehub.repository.UserRepository;
import com.servicehub.util.TextSanitizer;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
@Transactional
public class UserService {

    private final UserRepository userRepository;
    private final ServiceOfferingRepository serviceRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, ServiceOfferingRepository serviceRepository,
                       PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.serviceRepository = serviceRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public UserResponse create(UserRequest request) {
        if (request.role() == UserRole.ADMIN) {
            throw new BusinessException("Não é possível se cadastrar como ADMIN");
        }
        String email = normalizeEmail(request.email());
        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("O e-mail " + email + " já está cadastrado");
        }

        User user = new User();
        user.setFullName(TextSanitizer.clean(request.fullName()));
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setPhone(request.phone());
        user.setBio(TextSanitizer.clean(request.bio()));
        user.setRole(request.role());
        return UserResponse.from(userRepository.save(user));
    }

    @Transactional(readOnly = true)
    public Page<UserResponse> findAll(String name, UserRole role, Pageable pageable) {
        boolean hasName = name != null && !name.isBlank();
        Page<User> users;
        if (hasName && role != null) {
            users = userRepository.findByFullNameContainingIgnoreCaseAndRole(name.trim(), role, pageable);
        } else if (hasName) {
            users = userRepository.findByFullNameContainingIgnoreCase(name.trim(), pageable);
        } else if (role != null) {
            users = userRepository.findByRole(role, pageable);
        } else {
            users = userRepository.findAll(pageable);
        }
        return users.map(UserResponse::from);
    }

    @Transactional(readOnly = true)
    public UserResponse findById(Long id) {
        return UserResponse.from(getUser(id));
    }

    public UserResponse update(Long id, UserRequest request) {
        User user = getUser(id);
        String email = normalizeEmail(request.email());
        ensureEmailAvailable(email, id);
        ensureRoleChangeAllowed(user, request.role());

        user.setFullName(TextSanitizer.clean(request.fullName()));
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setPhone(request.phone());
        user.setBio(TextSanitizer.clean(request.bio()));
        user.setRole(request.role());
        return UserResponse.from(userRepository.saveAndFlush(user));
    }

    public UserResponse patch(Long id, UserUpdateRequest request) {
        User user = getUser(id);

        if (request.email() != null) {
            String email = normalizeEmail(request.email());
            ensureEmailAvailable(email, id);
            user.setEmail(email);
        }
        if (request.role() != null) {
            ensureRoleChangeAllowed(user, request.role());
            user.setRole(request.role());
        }
        if (request.fullName() != null) {
            user.setFullName(TextSanitizer.clean(request.fullName()));
        }
        if (request.password() != null) {
            user.setPasswordHash(passwordEncoder.encode(request.password()));
        }
        if (request.phone() != null) {
            user.setPhone(request.phone());
        }
        if (request.bio() != null) {
            user.setBio(TextSanitizer.clean(request.bio()));
        }
        if (request.active() != null) {
            user.setActive(request.active());
        }
        return UserResponse.from(userRepository.saveAndFlush(user));
    }

    public void delete(Long id) {
        if (!userRepository.existsById(id)) {
            throw new ResourceNotFoundException("Usuário", id);
        }
        // Os serviços do prestador são removidos pelo ON DELETE CASCADE da FK
        userRepository.deleteById(id);
    }

    private User getUser(Long id) {
        return userRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Usuário", id));
    }

    private void ensureEmailAvailable(String email, Long id) {
        if (userRepository.existsByEmailAndIdNot(email, id)) {
            throw new ConflictException("O e-mail " + email + " já está cadastrado");
        }
    }

    private void ensureRoleChangeAllowed(User user, UserRole newRole) {
        if (user.getRole() == UserRole.PROVIDER && newRole == UserRole.CLIENT
                && serviceRepository.existsByProviderId(user.getId())) {
            throw new BusinessException("O prestador possui serviços cadastrados e não pode virar CLIENT. "
                    + "Remova os serviços antes de trocar o perfil");
        }
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
