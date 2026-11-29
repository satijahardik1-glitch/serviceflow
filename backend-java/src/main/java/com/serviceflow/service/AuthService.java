package com.serviceflow.service;

import static com.serviceflow.service.Strings.blankToNull;
import static com.serviceflow.service.Strings.isBlank;

import com.serviceflow.config.AppProperties;
import com.serviceflow.domain.ServiceCategory;
import com.serviceflow.domain.TechnicianProfile;
import com.serviceflow.domain.User;
import com.serviceflow.repo.ServiceCategoryRepository;
import com.serviceflow.repo.TechnicianProfileRepository;
import com.serviceflow.repo.UserRepository;
import com.serviceflow.security.JwtService;
import com.serviceflow.security.SlidingWindowLimiter;
import com.serviceflow.web.ApiException;
import com.serviceflow.web.Mapper;
import com.serviceflow.web.dto.Dto.LoginRequest;
import com.serviceflow.web.dto.Dto.RegisterRequest;
import com.serviceflow.web.dto.Dto.TokenOut;
import com.serviceflow.web.dto.Dto.UserOut;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private static final int MAX_FAILED_LOGINS = 5;
    private static final long LOCKOUT_SECONDS = 15 * 60;

    private final UserRepository users;
    private final ServiceCategoryRepository categories;
    private final TechnicianProfileRepository profiles;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final SlidingWindowLimiter limiter;
    private final AppProperties props;
    private final Mapper mapper;

    public AuthService(UserRepository users, ServiceCategoryRepository categories, TechnicianProfileRepository profiles,
                       PasswordEncoder encoder, JwtService jwt, SlidingWindowLimiter limiter, AppProperties props, Mapper mapper) {
        this.users = users;
        this.categories = categories;
        this.profiles = profiles;
        this.encoder = encoder;
        this.jwt = jwt;
        this.limiter = limiter;
        this.props = props;
        this.mapper = mapper;
    }

    @Transactional
    public TokenOut register(RegisterRequest r) {
        String email = r.email().strip().toLowerCase(Locale.ROOT);
        if (users.findByEmail(email).isPresent()) {
            throw ApiException.conflict("An account with this email already exists");
        }
        String role = r.role() == null ? "customer" : r.role();
        String city = blankToNull(r.city());

        Set<ServiceCategory> offered = new HashSet<>();
        if (role.equals("technician")) {
            if (city == null) {
                throw ApiException.unprocessable("City is required for technicians");
            }
            Set<Long> ids = r.categoryIds() == null ? Set.of() : new LinkedHashSet<>(r.categoryIds());
            if (ids.isEmpty()) {
                throw ApiException.unprocessable("Select at least one service category");
            }
            List<ServiceCategory> found = categories.findAllById(ids);
            if (found.size() != ids.size()) {
                throw ApiException.unprocessable("One or more service categories are invalid");
            }
            offered.addAll(found);
        }

        User user = new User();
        user.name = r.name().strip();
        user.email = email;
        user.hashedPassword = encoder.encode(r.password());
        user.role = role;
        user.phone = blankToNull(r.phone());
        user.city = city;
        users.save(user);

        if (role.equals("technician")) {
            TechnicianProfile profile = new TechnicianProfile();
            profile.user = user;
            profile.bio = blankToNull(r.bio());
            profile.city = city;
            profile.baseRate = r.baseRate() == null ? 0 : r.baseRate();
            profile.experienceYears = r.experienceYears() == null ? 0 : r.experienceYears();
            profile.categories = offered;
            profile.verificationStatus = "pending";
            profiles.save(profile);
        }
        return token(user);
    }

    @Transactional(readOnly = true)
    public TokenOut login(LoginRequest r) {
        String email = r.email().strip().toLowerCase(Locale.ROOT);
        String failKey = "login-fail:" + email;
        if (props.rateLimitEnabled() && limiter.count(failKey, LOCKOUT_SECONDS) >= MAX_FAILED_LOGINS) {
            // temporary lockout after repeated failures
            throw ApiException.tooManyRequests("Too many requests. Please try again later.", LOCKOUT_SECONDS);
        }
        User user = users.findByEmail(email).orElse(null);
        if (user == null || !encoder.matches(r.password(), user.hashedPassword)) {
            limiter.add(failKey);
            throw ApiException.unauthorized("Invalid email or password");
        }
        if (!user.isActive) {
            throw ApiException.forbidden("This account has been deactivated");
        }
        limiter.clear(failKey);
        return token(user);
    }

    @Transactional(readOnly = true)
    public UserOut me(long userId) {
        return mapper.user(users.findById(userId).orElseThrow(() -> ApiException.unauthorized("Could not validate credentials")));
    }

    private TokenOut token(User user) {
        return new TokenOut(jwt.create(user.id, user.role), "bearer", mapper.user(user));
    }
}
