package com.serviceflow.service;

import static com.serviceflow.service.Strings.blankToNull;
import static com.serviceflow.service.Strings.isBlank;

import com.serviceflow.domain.DiagnosisRule;
import com.serviceflow.domain.ServiceCategory;
import com.serviceflow.domain.TechnicianProfile;
import com.serviceflow.domain.User;
import com.serviceflow.repo.BookingRepository;
import com.serviceflow.repo.DiagnosisRuleRepository;
import com.serviceflow.repo.ServiceCategoryRepository;
import com.serviceflow.repo.TechnicianProfileRepository;
import com.serviceflow.repo.UserRepository;
import com.serviceflow.web.ApiException;
import com.serviceflow.web.Mapper;
import com.serviceflow.web.Mapper.IdView;
import com.serviceflow.web.OffsetPageRequest;
import com.serviceflow.web.dto.Dto.AdminMetrics;
import com.serviceflow.web.dto.Dto.BookingOut;
import com.serviceflow.web.dto.Dto.CategoryCreate;
import com.serviceflow.web.dto.Dto.CategoryOut;
import com.serviceflow.web.dto.Dto.RuleOut;
import com.serviceflow.web.dto.Dto.RuleRequest;
import com.serviceflow.web.dto.Dto.TechnicianOut;
import com.serviceflow.web.dto.Dto.UserOut;
import com.serviceflow.web.dto.Dto.VerificationUpdate;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminService {

    private static final Logger log = LoggerFactory.getLogger("serviceflow.admin");

    private final UserRepository users;
    private final TechnicianProfileRepository profiles;
    private final BookingRepository bookings;
    private final ServiceCategoryRepository categories;
    private final DiagnosisRuleRepository rules;
    private final BookingService bookingService;
    private final Mapper mapper;

    public AdminService(UserRepository users, TechnicianProfileRepository profiles, BookingRepository bookings,
                        ServiceCategoryRepository categories, DiagnosisRuleRepository rules, BookingService bookingService, Mapper mapper) {
        this.users = users;
        this.profiles = profiles;
        this.bookings = bookings;
        this.categories = categories;
        this.rules = rules;
        this.bookingService = bookingService;
        this.mapper = mapper;
    }

    private static Map<String, Long> toMap(List<Object[]> rows) {
        return rows.stream().collect(Collectors.toMap(r -> (String) r[0], r -> ((Number) r[1]).longValue()));
    }

    // ------------------------------------------------------------------ metrics, users, bookings
    @Transactional(readOnly = true)
    public AdminMetrics metrics() {
        Map<String, Long> roles = toMap(users.countByRole());
        Map<String, Long> verification = toMap(profiles.countByStatus());
        Map<String, Long> bookingStatus = toMap(bookings.countByStatus());
        Double value = bookings.completedValue();
        Double avgRating = profiles.averageRating();
        return new AdminMetrics(
                roles.values().stream().mapToLong(Long::longValue).sum(),
                roles.getOrDefault("customer", 0L), roles.getOrDefault("technician", 0L),
                verification.getOrDefault("pending", 0L), verification.getOrDefault("verified", 0L),
                verification.getOrDefault("rejected", 0L),
                bookingStatus.values().stream().mapToLong(Long::longValue).sum(), bookingStatus,
                Math.round((value == null ? 0 : value) * 100) / 100.0,
                Math.round((avgRating == null ? 0 : avgRating) * 100) / 100.0);
    }

    @Transactional(readOnly = true)
    public PageResult<UserOut> users(String role, int limit, int offset) {
        Pageable page = OffsetPageRequest.of(limit, offset, Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        Page<User> result = isBlank(role) ? users.findAll(page) : users.findByRole(role, page);
        return new PageResult<>(result.getContent().stream().map(mapper::user).toList(), result.getTotalElements());
    }

    @Transactional
    public UserOut setUserActive(long adminId, long userId, boolean active) {
        User target = users.findById(userId).orElseThrow(() -> ApiException.notFound("User not found"));
        if (target.role.equals("admin")) {
            throw ApiException.badRequest("Admin accounts cannot be deactivated here");
        }
        target.isActive = active;
        log.info("admin={} set user={} active={}", adminId, target.id, active);
        return mapper.user(target);
    }

    @Transactional(readOnly = true)
    public PageResult<BookingOut> bookings(String status, int limit, int offset) {
        Pageable page = OffsetPageRequest.of(limit, offset, Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        var result = isBlank(status) ? bookings.findAll(page) : bookings.findByStatus(status, page);
        return new PageResult<>(bookingService.toOut(result.getContent()), result.getTotalElements());
    }

    // ------------------------------------------------------------------ technician verification
    @Transactional(readOnly = true)
    public PageResult<TechnicianOut> technicians(long adminId, String status, int limit, int offset) {
        Pageable page = OffsetPageRequest.of(limit, offset, Sort.by(Sort.Order.desc("id")));
        Page<TechnicianProfile> result = isBlank(status) ? profiles.findAll(page) : profiles.findByVerificationStatus(status, page);
        log.info("admin={} viewed ID details of {} technicians", adminId, result.getNumberOfElements()); // audit trail
        return new PageResult<>(result.getContent().stream().map(t -> mapper.technician(t, IdView.FULL, null, null, null, null)).toList(),
                result.getTotalElements());
    }

    @Transactional
    public TechnicianOut reviewVerification(long adminId, long technicianId, VerificationUpdate d) {
        TechnicianProfile t = profiles.findById(technicianId).orElseThrow(() -> ApiException.notFound("Technician not found"));
        if (d.status().equals("verified") && (isBlank(t.idDocumentType) || isBlank(t.idDocumentNumber))) {
            throw ApiException.conflict("Technician has not submitted ID details yet");
        }
        if (d.status().equals("rejected") && isBlank(d.note())) {
            throw ApiException.unprocessable("Please add a note explaining the rejection");
        }
        t.verificationStatus = d.status();
        t.verificationNote = blankToNull(d.note());
        log.info("admin={} set technician={} verification={}", adminId, t.id, d.status());
        return mapper.technician(t, IdView.FULL, null, null, null, null);
    }

    // ------------------------------------------------------------------ categories and diagnosis rules
    private static String slugify(String name) {
        return name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
    }

    @Transactional
    public CategoryOut createCategory(CategoryCreate d) {
        String name = d.name().strip();
        String slug = slugify(name);
        if (slug.isEmpty()) {
            throw ApiException.unprocessable("Category name must contain letters or numbers");
        }
        if (categories.existsByNameOrSlug(name, slug)) {
            throw ApiException.conflict("A category with this name already exists");
        }
        ServiceCategory c = new ServiceCategory();
        c.name = name;
        c.slug = slug;
        c.description = d.description() == null ? "" : d.description().strip();
        c.icon = isBlank(d.icon()) ? "🛠️" : d.icon();
        categories.saveAndFlush(c);

        // every category gets a fallback rule so diagnosis always returns something
        DiagnosisRule fallback = new DiagnosisRule();
        fallback.categoryId = c.id;
        fallback.symptom = "Other " + name + " issue";
        fallback.keywords = "";
        fallback.diagnosis = "General " + name.toLowerCase(Locale.ROOT) + " fault - needs on-site inspection";
        fallback.minPrice = 300;
        fallback.maxPrice = 1000;
        fallback.estimatedMinutes = 60;
        fallback.priority = 0;
        fallback.isDefault = true;
        rules.save(fallback);
        return mapper.category(c);
    }

    @Transactional
    public void deleteCategory(long categoryId) {
        ServiceCategory c = categories.findById(categoryId).orElseThrow(() -> ApiException.notFound("Category not found"));
        if (bookings.countByCategory_Id(categoryId) > 0) {
            throw ApiException.conflict("This category has bookings and cannot be deleted");
        }
        if (profiles.countOfferingCategory(categoryId) > 0) {
            throw ApiException.conflict("Technicians still offer this category and it cannot be deleted");
        }
        rules.deleteAll(rules.findByCategoryId(categoryId));
        categories.delete(c);
    }

    @Transactional(readOnly = true)
    public List<RuleOut> listRules(long categoryId) {
        return rules.findByCategoryId(categoryId).stream()
                .sorted(Comparator.comparing((DiagnosisRule r) -> r.isDefault)
                        .thenComparingInt(r -> -r.priority)
                        .thenComparing(r -> r.id))
                .map(mapper::rule)
                .toList();
    }

    private static String normaliseKeywords(String keywords) {
        if (keywords == null) {
            return "";
        }
        Set<String> cleaned = new LinkedHashSet<>();
        for (String k : keywords.split(",")) {
            String key = k.strip().toLowerCase(Locale.ROOT);
            if (!key.isEmpty()) {
                cleaned.add(key);
            }
        }
        return String.join(",", cleaned);
    }

    private void applyAndValidate(DiagnosisRule rule, RuleRequest d) {
        if (d.maxPrice() < d.minPrice()) {
            throw ApiException.unprocessable("Maximum price must be at least the minimum price");
        }
        String keywords = normaliseKeywords(d.keywords());
        boolean isDefault = Boolean.TRUE.equals(d.isDefault());
        if (!isDefault && keywords.isEmpty()) {
            throw ApiException.unprocessable("Add at least one keyword (only the fallback rule may have none)");
        }
        rule.symptom = d.symptom().strip();
        rule.keywords = keywords;
        rule.diagnosis = d.diagnosis().strip();
        rule.minPrice = d.minPrice();
        rule.maxPrice = d.maxPrice();
        rule.estimatedMinutes = d.estimatedMinutes();
        rule.priority = d.priority() == null ? 0 : d.priority();
        rule.isDefault = isDefault;
    }

    @Transactional
    public RuleOut createRule(RuleRequest d) {
        if (d.categoryId() == null) {
            throw ApiException.unprocessable("category_id is required");
        }
        if (!categories.existsById(d.categoryId())) {
            throw ApiException.notFound("Category not found");
        }
        DiagnosisRule rule = new DiagnosisRule();
        rule.categoryId = d.categoryId();
        applyAndValidate(rule, d);
        rules.saveAndFlush(rule);
        if (rule.isDefault) {
            rules.clearOtherDefaults(rule.categoryId, rule.id);
        }
        return mapper.rule(rule);
    }

    @Transactional
    public RuleOut updateRule(long ruleId, RuleRequest d) {
        DiagnosisRule rule = rules.findById(ruleId).orElseThrow(() -> ApiException.notFound("Rule not found"));
        if (rule.isDefault && !Boolean.TRUE.equals(d.isDefault())) {
            throw ApiException.conflict("Mark another rule as the fallback instead of unsetting this one");
        }
        applyAndValidate(rule, d);
        rules.saveAndFlush(rule);
        if (rule.isDefault) {
            rules.clearOtherDefaults(rule.categoryId, rule.id);
        }
        return mapper.rule(rule);
    }

    @Transactional
    public void deleteRule(long ruleId) {
        DiagnosisRule rule = rules.findById(ruleId).orElseThrow(() -> ApiException.notFound("Rule not found"));
        if (rule.isDefault) {
            throw ApiException.conflict("The fallback rule cannot be deleted - mark another rule as fallback first");
        }
        rules.delete(rule);
    }
}
