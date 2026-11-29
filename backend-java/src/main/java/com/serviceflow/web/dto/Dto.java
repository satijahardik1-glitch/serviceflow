package com.serviceflow.web.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

/**
 * Request/response records. JSON is snake_case (configured globally) so the existing frontend works unchanged;
 * boolean "is_*" fields carry explicit names.
 */
public final class Dto {

    private Dto() {}

    // ------------------------------------------------------------------ responses
    public record UserOut(Long id, String name, String email, String role, String phone, String city,
                          @JsonProperty("is_active") boolean isActive, OffsetDateTime createdAt) {}

    public record TokenOut(String accessToken, String tokenType, UserOut user) {}

    public record CategoryOut(Long id, String name, String slug, String description, String icon) {}

    public record DiagnosisOut(Long categoryId, String categoryName, String diagnosis, int estimatedMinutes,
                               double minPrice, double maxPrice, List<String> matchedKeywords, double confidence,
                               @JsonProperty("is_fallback") boolean isFallback, String symptom) {}

    public record ReviewOut(Long id, int rating, String comment, String customerName, OffsetDateTime createdAt) {}

    /** One shape for public, self and admin views; unused fields are null and omitted from the JSON. */
    public record TechnicianOut(Long id, Long userId, String name, String city, String bio, List<CategoryOut> categories,
                                double baseRate, int experienceYears, @JsonProperty("is_available") boolean isAvailable,
                                String verificationStatus, double avgRating, int reviewCount,
                                Double score, List<String> reasons, List<ReviewOut> reviews,
                                @JsonProperty("is_saved") Boolean isSaved,
                                String email, String phone, String idDocumentType, String idDocumentNumber,
                                String verificationNote) {}

    public record BookingOut(Long id, String status, Long customerId, String customerName, String customerPhone,
                             Long technicianId, String technicianName, Long categoryId, String categoryName,
                             String problemDescription, String diagnosis, double estimatedMinPrice,
                             double estimatedMaxPrice, int estimatedMinutes, String address, String city,
                             OffsetDateTime scheduledAt, OffsetDateTime createdAt, ReviewOut review) {}

    public record AdminMetrics(long totalUsers, long customers, long technicians, long techniciansPending,
                               long techniciansVerified, long techniciansRejected, long totalBookings,
                               Map<String, Long> bookingsByStatus, double completedValueEstimate,
                               double averagePlatformRating) {}

    public record RuleOut(Long id, Long categoryId, String symptom, String keywords, String diagnosis, double minPrice,
                          double maxPrice, int estimatedMinutes, int priority, @JsonProperty("is_default") boolean isDefault) {}

    // ------------------------------------------------------------------ requests
    public record RegisterRequest(
            @NotBlank(message = "Name is required") @Size(min = 2, max = 120, message = "Name must be 2-120 characters") String name,
            @NotBlank(message = "Email is required") @jakarta.validation.constraints.Email(message = "Enter a valid email address") String email,
            @NotNull(message = "Password is required") @Size(min = 8, max = 72, message = "Password must be 8-72 characters")
            @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).*$", message = "Password must contain at least one letter and one number") String password,
            @Size(max = 30, message = "Phone is too long") String phone,
            @Size(max = 100, message = "City is too long") String city,
            @Pattern(regexp = "customer|technician", message = "Role must be customer or technician") String role,
            List<Long> categoryIds,
            @Size(max = 2000, message = "Bio is too long") String bio,
            @PositiveOrZero(message = "Visit charge cannot be negative") Double baseRate,
            @Min(value = 0, message = "Experience cannot be negative") @Max(value = 60, message = "Experience must be 60 years or less") Integer experienceYears) {}

    public record LoginRequest(@NotBlank(message = "Email is required") String email,
                               @NotBlank(message = "Password is required") String password) {}

    public record DiagnoseRequest(@NotNull(message = "category_id is required") Long categoryId,
                                  @Size(max = 2000, message = "Description is too long") String description,
                                  List<String> symptoms) {}

    public record ProfileUpdate(
            @Size(max = 2000, message = "Bio is too long") String bio,
            @Size(min = 2, max = 100, message = "City must be 2-100 characters") String city,
            @Size(max = 30, message = "Phone is too long") String phone,
            @PositiveOrZero(message = "Visit charge cannot be negative") Double baseRate,
            @Min(value = 0, message = "Experience cannot be negative") @Max(value = 60, message = "Experience must be 60 years or less") Integer experienceYears,
            List<Long> categoryIds,
            @Size(max = 50, message = "ID type is too long") String idDocumentType,
            @Size(max = 100, message = "ID number is too long") String idDocumentNumber) {}

    public record AvailabilityUpdate(@NotNull(message = "is_available is required") @JsonProperty("is_available") Boolean isAvailable) {}

    public record BookingCreate(
            @NotNull(message = "technician_id is required") Long technicianId,
            @NotNull(message = "category_id is required") Long categoryId,
            @NotBlank(message = "Describe the problem") @Size(min = 5, max = 2000, message = "Problem description must be 5-2000 characters") String problemDescription,
            List<String> symptoms,
            @NotBlank(message = "Address is required") @Size(min = 5, max = 500, message = "Address must be 5-500 characters") String address,
            @NotBlank(message = "City is required") @Size(min = 2, max = 100, message = "City must be 2-100 characters") String city,
            @NotNull(message = "Preferred date and time is required") OffsetDateTime scheduledAt) {}

    public record StatusUpdate(@NotNull(message = "status is required")
                               @Pattern(regexp = "accepted|rejected|in_progress|completed|cancelled", message = "Invalid status") String status) {}

    public record ReviewCreate(@NotNull(message = "Rating is required") @Min(value = 1, message = "Rating must be 1-5") @Max(value = 5, message = "Rating must be 1-5") Integer rating,
                               @Size(max = 2000, message = "Comment is too long") String comment) {}

    public record VerificationUpdate(@NotNull(message = "status is required") @Pattern(regexp = "pending|verified|rejected", message = "Invalid status") String status,
                                     @Size(max = 1000, message = "Note is too long") String note) {}

    public record UserStatusUpdate(@NotNull(message = "is_active is required") @JsonProperty("is_active") Boolean isActive) {}

    public record CategoryCreate(@NotBlank(message = "Name is required") @Size(min = 2, max = 80, message = "Name must be 2-80 characters") String name,
                                 @Size(max = 500, message = "Description is too long") String description,
                                 @Size(max = 16, message = "Icon is too long") String icon) {}

    /** Create (categoryId required) and update (categoryId ignored) share this shape. */
    public record RuleRequest(Long categoryId,
                              @NotBlank(message = "Symptom is required") @Size(min = 2, max = 120, message = "Symptom must be 2-120 characters") String symptom,
                              @Size(max = 2000, message = "Keywords are too long") String keywords,
                              @NotBlank(message = "Diagnosis is required") @Size(min = 3, max = 255, message = "Diagnosis must be 3-255 characters") String diagnosis,
                              @NotNull(message = "Minimum price is required") @PositiveOrZero(message = "Minimum price cannot be negative") Double minPrice,
                              @NotNull(message = "Maximum price is required") @PositiveOrZero(message = "Maximum price cannot be negative") Double maxPrice,
                              @NotNull(message = "Estimated minutes is required") @Min(value = 5, message = "Minutes must be 5-1440") @Max(value = 1440, message = "Minutes must be 5-1440") Integer estimatedMinutes,
                              @Min(value = 0, message = "Priority must be 0-100") @Max(value = 100, message = "Priority must be 0-100") Integer priority,
                              @JsonProperty("is_default") Boolean isDefault) {}
}
