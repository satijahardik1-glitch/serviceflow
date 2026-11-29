package com.serviceflow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.serviceflow.security.SlidingWindowLimiter;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

/** End-to-end API tests against an in-memory H2 database seeded with the demo data (rolled back after each test). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ApiIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired SlidingWindowLimiter limiter;
    @Autowired JdbcTemplate jdbc;
    @PersistenceContext EntityManager em;

    record Resp(int status, JsonNode body, MockHttpServletResponse raw) {}

    @BeforeEach
    void resetLimiter() {
        limiter.reset();
    }

    // ------------------------------------------------------------------ helpers
    Resp send(MockHttpServletRequestBuilder request, String token, Object body) throws Exception {
        if (token != null) request.header("Authorization", "Bearer " + token);
        if (body != null) request.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
        MockHttpServletResponse raw = mvc.perform(request).andReturn().getResponse();
        String text = raw.getContentAsString(StandardCharsets.UTF_8);
        return new Resp(raw.getStatus(), text.isBlank() ? null : json.readTree(text), raw);
    }

    String token(String email) throws Exception {
        String password = email.startsWith("admin") ? "Admin@123" : email.endsWith("example.com") ? "Customer@123" : "Tech@1234";
        Resp r = send(post("/api/auth/login"), null, Map.of("email", email, "password", password));
        assertEquals(200, r.status(), String.valueOf(r.body()));
        return r.body().get("access_token").asText();
    }

    static String future(int days, int hour) {
        OffsetDateTime t = OffsetDateTime.now(ZoneOffset.UTC).plusDays(days).withHour(hour).withMinute(0).withSecond(0).withNano(0);
        return DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(t);
    }

    long techId(String name) throws Exception {
        for (JsonNode t : send(get("/api/technicians/match"), null, null).body()) {
            if (t.get("name").asText().equals(name)) return t.get("id").asLong();
        }
        throw new AssertionError("technician not found: " + name);
    }

    Map<String, Object> bookingBody(String technician, String when) throws Exception {
        Map<String, Object> b = new HashMap<>();
        b.put("technician_id", techId(technician));
        b.put("category_id", 1);
        b.put("problem_description", "Sparking socket in the kitchen");
        b.put("address", "14 Model Town");
        b.put("city", "Jalandhar");
        b.put("scheduled_at", when);
        return b;
    }

    // ------------------------------------------------------------------ auth & RBAC
    @Test
    void loginSucceedsAndWrongPasswordIsRejected() throws Exception {
        assertEquals(200, send(post("/api/auth/login"), null, Map.of("email", "neha@example.com", "password", "Customer@123")).status());
        assertEquals(401, send(post("/api/auth/login"), null, Map.of("email", "neha@example.com", "password", "nope")).status());
    }

    @Test
    void protectedRoutesRequireAuthenticationAndTheRightRole() throws Exception {
        String customer = token("neha@example.com");
        assertEquals(401, send(get("/api/admin/metrics"), null, null).status());
        assertEquals(403, send(get("/api/admin/metrics"), customer, null).status());
        assertEquals(403, send(get("/api/technicians/me"), customer, null).status());
        assertEquals(401, send(get("/api/bookings/mine"), "garbage", null).status());
    }

    @Test
    void registrationRules() throws Exception {
        Map<String, Object> ok = new HashMap<>(Map.of("name", "Test User", "email", "t@x.com", "password", "password1"));
        assertEquals(201, send(post("/api/auth/register"), null, ok).status());
        assertEquals(409, send(post("/api/auth/register"), null, ok).status()); // duplicate email

        Map<String, Object> admin = new HashMap<>(ok);
        admin.put("email", "a@x.com");
        admin.put("role", "admin");
        assertEquals(422, send(post("/api/auth/register"), null, admin).status()); // no self-service admin

        Map<String, Object> weak = new HashMap<>(ok);
        weak.put("email", "b@x.com");
        weak.put("password", "alllettersonly");
        assertEquals(422, send(post("/api/auth/register"), null, weak).status());

        Map<String, Object> tech = new HashMap<>(ok);
        tech.put("email", "c@x.com");
        tech.put("role", "technician");
        assertEquals(422, send(post("/api/auth/register"), null, tech).status()); // needs city + categories
        tech.put("city", "Patiala");
        tech.put("category_ids", java.util.List.of(2));
        Resp created = send(post("/api/auth/register"), null, tech);
        assertEquals(201, created.status());
        assertEquals("technician", created.body().get("user").get("role").asText());
        tech.put("email", "d@x.com");
        tech.put("category_ids", java.util.List.of(999));
        assertEquals(422, send(post("/api/auth/register"), null, tech).status());
    }

    @Test
    void loginLocksOutAfterRepeatedFailures() throws Exception {
        for (int i = 0; i < 5; i++) {
            assertEquals(401, send(post("/api/auth/login"), null, Map.of("email", "neha@example.com", "password", "bad")).status());
        }
        Resp locked = send(post("/api/auth/login"), null, Map.of("email", "neha@example.com", "password", "Customer@123"));
        assertEquals(429, locked.status());
        assertNotNull(locked.raw().getHeader("Retry-After"));
    }

    // ------------------------------------------------------------------ diagnosis & matching
    @Test
    void diagnosisEngineThroughTheApi() throws Exception {
        Resp safety = send(post("/api/services/diagnose"), null,
                Map.of("category_id", 1, "description", "lights flicker and there is a burning smell"));
        assertTrue(safety.body().get("diagnosis").asText().contains("safety-critical"));
        assertFalse(safety.body().get("is_fallback").asBoolean());

        Resp chip = send(post("/api/services/diagnose"), null, Map.of("category_id", 3, "symptoms", java.util.List.of("Not cooling")));
        assertTrue(chip.body().get("confidence").asDouble() > 0.5);
        assertTrue(chip.body().get("min_price").asDouble() < chip.body().get("max_price").asDouble());

        assertTrue(send(post("/api/services/diagnose"), null, Map.of("category_id", 2, "description", "something odd")).body().get("is_fallback").asBoolean());
        assertEquals(422, send(post("/api/services/diagnose"), null, Map.of("category_id", 1)).status());
        assertEquals(404, send(post("/api/services/diagnose"), null, Map.of("category_id", 999, "description", "x")).status());
    }

    @Test
    void matchingReturnsOnlyVerifiedTechniciansRankedByScore() throws Exception {
        JsonNode everyone = send(get("/api/technicians/match"), null, null).body();
        for (JsonNode t : everyone) {
            assertEquals("verified", t.get("verification_status").asText());
            assertFalse(t.get("name").asText().equals("Sandeep Verma")); // pending
            assertFalse(t.get("name").asText().equals("Vikram Chauhan")); // rejected
            assertFalse(t.has("email")); // contact and ID data never leak in public results
            assertFalse(t.has("id_document_number"));
        }
        JsonNode ranked = send(get("/api/technicians/match?category_id=1&city=Jalandhar"), null, null).body();
        assertEquals("Rajesh Kumar", ranked.get(0).get("name").asText());
        assertTrue(ranked.get(0).get("score").asDouble() >= ranked.get(ranked.size() - 1).get("score").asDouble());
    }

    // ------------------------------------------------------------------ bookings
    @Test
    void fullBookingLifecycleAndReview() throws Exception {
        String customer = token("neha@example.com");
        String rajesh = token("rajesh@serviceflow.com");
        long id = techId("Rajesh Kumar");
        JsonNode before = send(get("/api/technicians/" + id), null, null).body();

        Resp created = send(post("/api/bookings"), customer, bookingBody("Rajesh Kumar", future(3, 10)));
        assertEquals(201, created.status(), String.valueOf(created.body()));
        JsonNode booking = created.body();
        long bookingId = booking.get("id").asLong();
        assertEquals("pending", booking.get("status").asText());
        assertTrue(booking.get("diagnosis").asText().contains("safety-critical"));
        assertFalse(booking.has("customer_phone")); // hidden until accepted

        String url = "/api/bookings/" + bookingId + "/status";
        assertEquals(409, send(patch(url), rajesh, Map.of("status", "completed")).status()); // invalid jump
        assertEquals(409, send(post("/api/bookings/" + bookingId + "/review"), customer, Map.of("rating", 5)).status()); // not completed
        for (String next : new String[] {"accepted", "in_progress", "completed"}) {
            Resp r = send(patch(url), rajesh, Map.of("status", next));
            assertEquals(200, r.status(), String.valueOf(r.body()));
            assertEquals(next, r.body().get("status").asText());
            if (next.equals("accepted")) assertTrue(r.body().has("customer_phone"));
        }

        assertEquals(422, send(post("/api/bookings/" + bookingId + "/review"), customer, Map.of("rating", 6)).status());
        assertEquals(201, send(post("/api/bookings/" + bookingId + "/review"), customer, Map.of("rating", 1, "comment", "late")).status());
        assertEquals(409, send(post("/api/bookings/" + bookingId + "/review"), customer, Map.of("rating", 1)).status()); // once only

        JsonNode after = send(get("/api/technicians/" + id), null, null).body();
        assertEquals(before.get("review_count").asInt() + 1, after.get("review_count").asInt());
        assertTrue(after.get("avg_rating").asDouble() < before.get("avg_rating").asDouble());
    }

    @Test
    void bookingAccessControlAndValidation() throws Exception {
        String neha = token("neha@example.com");
        String arjun = token("arjun@example.com");
        String rajesh = token("rajesh@serviceflow.com");
        String amandeep = token("amandeep@serviceflow.com");
        long bookingId = send(post("/api/bookings"), neha, bookingBody("Rajesh Kumar", future(3, 10))).body().get("id").asLong();

        assertEquals(403, send(get("/api/bookings/" + bookingId), arjun, null).status());
        assertEquals(403, send(get("/api/bookings/" + bookingId), amandeep, null).status());
        assertEquals(200, send(get("/api/bookings/" + bookingId), rajesh, null).status());
        assertEquals(409, send(patch("/api/bookings/" + bookingId + "/status"), neha, Map.of("status", "accepted")).status());
        assertEquals("cancelled", send(patch("/api/bookings/" + bookingId + "/status"), neha, Map.of("status", "cancelled")).body().get("status").asText());

        String soon = DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(OffsetDateTime.now(ZoneOffset.UTC).plusMinutes(5));
        assertEquals(422, send(post("/api/bookings"), neha, bookingBody("Rajesh Kumar", soon)).status());
        Map<String, Object> wrongSkill = bookingBody("Rajesh Kumar", future(3, 10));
        wrongSkill.put("category_id", 2);
        assertEquals(400, send(post("/api/bookings"), neha, wrongSkill).status());
        assertEquals(403, send(post("/api/bookings"), rajesh, bookingBody("Rajesh Kumar", future(3, 10))).status());
    }

    @Test
    void overlappingJobsCannotBothBeConfirmed() throws Exception {
        String neha = token("neha@example.com");
        String arjun = token("arjun@example.com");
        String rajesh = token("rajesh@serviceflow.com");
        long first = send(post("/api/bookings"), neha, bookingBody("Rajesh Kumar", future(4, 10))).body().get("id").asLong();
        long clash = send(post("/api/bookings"), arjun, bookingBody("Rajesh Kumar", future(4, 10))).body().get("id").asLong(); // both pending: allowed

        assertEquals(200, send(patch("/api/bookings/" + first + "/status"), rajesh, Map.of("status", "accepted")).status());
        assertEquals(409, send(patch("/api/bookings/" + clash + "/status"), rajesh, Map.of("status", "accepted")).status()); // the race a pending-only check misses
        assertEquals(409, send(post("/api/bookings"), arjun, bookingBody("Rajesh Kumar", future(4, 11))).status());
        assertEquals(201, send(post("/api/bookings"), arjun, bookingBody("Rajesh Kumar", future(4, 14))).status());
    }

    @Test
    void trustedTechnicianList() throws Exception {
        String neha = token("neha@example.com");
        long id = techId("Amandeep Singh");
        assertEquals(201, send(post("/api/technicians/" + id + "/save"), neha, null).status());
        assertEquals(201, send(post("/api/technicians/" + id + "/save"), neha, null).status()); // idempotent
        assertTrue(send(get("/api/technicians/" + id), neha, null).body().get("is_saved").asBoolean());
        assertEquals(403, send(post("/api/technicians/" + id + "/save"), token("rajesh@serviceflow.com"), null).status());
        send(delete("/api/technicians/" + id + "/save"), neha, null);
        assertFalse(send(get("/api/technicians/" + id), neha, null).body().get("is_saved").asBoolean());
    }

    // ------------------------------------------------------------------ ID encryption & admin
    @Test
    void idNumbersAreEncryptedAtRestMaskedForOwnersAndFullForAdmins() throws Exception {
        String rajesh = token("rajesh@serviceflow.com");
        String admin = token("admin@serviceflow.com");

        for (String stored : jdbc.queryForList("select id_document_number from technician_profiles where id_document_number is not null", String.class)) {
            assertTrue(stored.startsWith("gAAAA"), "ID number must be stored as ciphertext");
        }
        JsonNode me = send(get("/api/technicians/me"), rajesh, null).body();
        assertTrue(me.get("id_document_number").asText().startsWith("••••"));
        assertTrue(me.get("id_document_number").asText().endsWith("1201"));

        JsonNode adminView = null;
        for (JsonNode t : send(get("/api/admin/technicians"), admin, null).body()) {
            if (t.get("name").asText().equals("Rajesh Kumar")) adminView = t;
        }
        assertNotNull(adminView);
        assertEquals("XXXX-XXXX-1201", adminView.get("id_document_number").asText());

        // echoing the mask back is a no-op; a new number re-queues verification and stays encrypted
        JsonNode unchanged = send(put("/api/technicians/me"), rajesh, Map.of("id_document_number", me.get("id_document_number").asText())).body();
        assertEquals("verified", unchanged.get("verification_status").asText());
        JsonNode changed = send(put("/api/technicians/me"), rajesh, Map.of("id_document_number", "ABCD-9999")).body();
        assertEquals("pending", changed.get("verification_status").asText());
        assertTrue(changed.get("id_document_number").asText().endsWith("9999"));
        em.flush(); // push Hibernate's pending changes so the raw JDBC read sees them
        String stored = jdbc.queryForObject("select id_document_number from technician_profiles where id = ?", String.class, changed.get("id").asLong());
        assertTrue(stored.startsWith("gAAAA"));
        for (JsonNode t : send(get("/api/technicians/match"), null, null).body()) {
            assertFalse(t.get("name").asText().equals("Rajesh Kumar")); // hidden until re-verified
        }
    }

    @Test
    void adminVerificationFlow() throws Exception {
        String admin = token("admin@serviceflow.com");
        JsonNode pending = send(get("/api/admin/technicians?status=pending"), admin, null).body().get(0);
        long id = pending.get("id").asLong();
        assertEquals(422, send(patch("/api/admin/technicians/" + id + "/verification"), admin, Map.of("status", "rejected")).status());
        Resp approved = send(patch("/api/admin/technicians/" + id + "/verification"), admin, Map.of("status", "verified"));
        assertEquals(200, approved.status());
        assertEquals("verified", approved.body().get("verification_status").asText());
        boolean listed = false;
        for (JsonNode t : send(get("/api/technicians/match"), null, null).body()) listed |= t.get("id").asLong() == id;
        assertTrue(listed);
    }

    @Test
    void adminMetricsUsersAndPagination() throws Exception {
        String admin = token("admin@serviceflow.com");
        JsonNode m = send(get("/api/admin/metrics"), admin, null).body();
        assertEquals(1, m.get("technicians_pending").asInt());
        assertEquals(5, m.get("technicians_verified").asInt());
        assertEquals(2, m.get("customers").asInt());

        Resp page = send(get("/api/admin/users?limit=3&offset=0"), admin, null);
        assertEquals(3, page.body().size());
        assertEquals(m.get("total_users").asInt(), Integer.parseInt(page.raw().getHeader("X-Total-Count")));
        assertEquals(422, send(get("/api/admin/users?limit=500"), admin, null).status());

        long victim = 0;
        for (JsonNode u : page.body()) if (!u.get("role").asText().equals("admin")) victim = u.get("id").asLong();
        assertFalse(send(patch("/api/admin/users/" + victim + "/status"), admin, Map.of("is_active", false)).body().get("is_active").asBoolean());
        long adminId = send(get("/api/admin/users?role=admin"), admin, null).body().get(0).get("id").asLong();
        assertEquals(400, send(patch("/api/admin/users/" + adminId + "/status"), admin, Map.of("is_active", false)).status());
    }

    @Test
    void adminManagesCategoriesAndDiagnosisRules() throws Exception {
        String admin = token("admin@serviceflow.com");
        Resp cat = send(post("/api/admin/categories"), admin, Map.of("name", "Painting", "icon", "🎨"));
        assertEquals(201, cat.status());
        long cid = cat.body().get("id").asLong();
        assertEquals(409, send(post("/api/admin/categories"), admin, Map.of("name", "Painting")).status());
        JsonNode rules = send(get("/api/admin/rules?category_id=" + cid), admin, null).body();
        assertEquals(1, rules.size());
        assertTrue(rules.get(0).get("is_default").asBoolean()); // automatic fallback rule

        Map<String, Object> rule = new HashMap<>(Map.of("category_id", cid, "symptom", "Peeling paint", "keywords", "Peeling, Flaking ,peeling",
                "diagnosis", "Moisture damage", "min_price", 900, "max_price", 600, "estimated_minutes", 120));
        assertEquals(422, send(post("/api/admin/rules"), admin, rule).status()); // min > max
        rule.put("max_price", 2500);
        JsonNode created = send(post("/api/admin/rules"), admin, rule).body();
        assertEquals("peeling,flaking", created.get("keywords").asText()); // normalised
        assertEquals("Moisture damage", send(post("/api/services/diagnose"), null,
                Map.of("category_id", cid, "description", "paint is peeling off")).body().get("diagnosis").asText()); // used immediately

        assertEquals(409, send(delete("/api/admin/rules/" + rules.get(0).get("id").asLong()), admin, null).status()); // fallback protected
        assertEquals(204, send(delete("/api/admin/rules/" + created.get("id").asLong()), admin, null).status());
        assertEquals(204, send(delete("/api/admin/categories/" + cid), admin, null).status());
        assertEquals(409, send(delete("/api/admin/categories/1"), admin, null).status()); // in use
    }

    // ------------------------------------------------------------------ platform
    @Test
    void healthEndpointsAndSecurityHeaders() throws Exception {
        assertEquals("ok", send(get("/api/health"), null, null).body().get("status").asText());
        Resp ready = send(get("/api/health/ready"), null, null);
        assertEquals(200, ready.status());
        assertEquals("nosniff", ready.raw().getHeader("X-Content-Type-Options"));
        assertEquals("DENY", ready.raw().getHeader("X-Frame-Options"));
        assertNotNull(ready.raw().getHeader("X-Request-ID"));
        assertEquals(404, send(get("/api/nope"), token("neha@example.com"), null).status());
    }
}
