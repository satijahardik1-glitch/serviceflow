package com.serviceflow.bootstrap;

import com.serviceflow.config.AppProperties;
import com.serviceflow.crypto.FieldCrypto;
import com.serviceflow.domain.Booking;
import com.serviceflow.domain.DiagnosisRule;
import com.serviceflow.domain.Review;
import com.serviceflow.domain.SavedTechnician;
import com.serviceflow.domain.ServiceCategory;
import com.serviceflow.domain.TechnicianProfile;
import com.serviceflow.domain.User;
import com.serviceflow.repo.BookingRepository;
import com.serviceflow.repo.DiagnosisRuleRepository;
import com.serviceflow.repo.ReviewRepository;
import com.serviceflow.repo.SavedTechnicianRepository;
import com.serviceflow.repo.ServiceCategoryRepository;
import com.serviceflow.repo.TechnicianProfileRepository;
import com.serviceflow.repo.UserRepository;
import com.serviceflow.service.RatingService;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Loads sample categories, diagnosis rules, users, technicians, bookings and reviews into an EMPTY database.
 * Development/test only: it never runs when ENVIRONMENT=production (default passwords would be a security hole).
 */
@Component
@Order(1)
public class DemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private record Category(String name, String slug, String description, String icon) {}

    private record SeedRule(String category, String symptom, String keywords, String diagnosis, double min, double max,
                            int minutes, int priority, boolean isDefault) {}

    private record Tech(String name, String email, String phone, String city, List<String> categories, double rate, int years,
                        String bio, String status, boolean available, String idType, String idNumber) {}

    private record Customer(String name, String email, String phone, String city) {}

    private record Rev(int rating, String comment) {}

    private static final List<Category> CATEGORIES = List.of(
            new Category("Electrical", "electrical", "Wiring, switches, fans, lighting and power faults", "⚡"),
            new Category("Plumbing", "plumbing", "Leaks, blockages, taps, toilets and water heaters", "🔧"),
            new Category("AC Repair", "ac-repair", "Air-conditioner cooling, servicing and gas refill", "❄️"),
            new Category("Carpentry", "carpentry", "Doors, furniture, cabinets and woodwork repair", "🪚"));

    private static final List<SeedRule> RULES = List.of(
            new SeedRule("electrical", "Tripping breaker / power cut", "trip,tripping,breaker,mcb,fuse,power cut,no power,blackout,overload", "Overloaded circuit or faulty MCB/breaker", 400, 1200, 60, 3, false),
            new SeedRule("electrical", "Flickering lights", "flicker,flickering,dim,blinking,loose bulb,holder", "Loose wiring or failing light fixture", 300, 900, 45, 1, false),
            new SeedRule("electrical", "Sparks or burning smell", "spark,sparking,burning smell,burnt,shock,hot socket,smoke", "Damaged socket or overheated wiring (safety-critical)", 500, 1800, 90, 9, false),
            new SeedRule("electrical", "Fan not working", "fan,ceiling fan,capacitor,slow fan,noisy fan,regulator", "Faulty fan capacitor or motor", 300, 800, 45, 1, false),
            new SeedRule("electrical", "Switch or socket not working", "switch,socket,plug point,loose switch,board,not working switch", "Worn switch or socket needing replacement", 200, 600, 30, 0, false),
            new SeedRule("electrical", "Other electrical issue", "", "General electrical fault - needs on-site inspection", 300, 1000, 60, 0, true),
            new SeedRule("plumbing", "Leaking tap or pipe", "leak,leaking,drip,dripping,tap,pipe burst,seepage,washer", "Worn washer or damaged pipe joint", 300, 1000, 45, 3, false),
            new SeedRule("plumbing", "Clogged drain", "clog,clogged,blocked,drain,choke,choked,slow drain,overflow,sink", "Drain or pipe blockage", 400, 1500, 60, 2, false),
            new SeedRule("plumbing", "Low water pressure", "low pressure,weak flow,pressure,trickle,aerator", "Scaling in pipes/aerator or a partly closed valve", 400, 1200, 60, 0, false),
            new SeedRule("plumbing", "Toilet or flush problem", "toilet,flush,cistern,commode,running toilet,wc", "Faulty flush mechanism or cistern valve", 350, 1100, 45, 1, false),
            new SeedRule("plumbing", "Geyser not heating", "geyser,water heater,no hot water,not heating,heating element", "Failed heating element or thermostat", 500, 1800, 75, 1, false),
            new SeedRule("plumbing", "Other plumbing issue", "", "General plumbing fault - needs on-site inspection", 300, 1000, 60, 0, true),
            new SeedRule("ac-repair", "Not cooling", "not cooling,warm air,no cooling,weak cooling,hot air,cooling", "Low refrigerant or dirty filters/coil", 600, 2500, 90, 2, false),
            new SeedRule("ac-repair", "Water leaking from indoor unit", "water leak,dripping,drain pipe,leaking ac,water dripping,leaking", "Clogged condensate drain line", 400, 1200, 60, 2, false),
            new SeedRule("ac-repair", "Strange noise", "noise,noisy,rattling,grinding,vibration,buzzing,loud", "Loose parts or failing fan motor/compressor", 500, 2000, 75, 1, false),
            new SeedRule("ac-repair", "Not turning on", "not turning on,won't start,wont start,dead,no power,remote,not starting,tripping", "Electrical/PCB or capacitor fault", 500, 2200, 75, 1, false),
            new SeedRule("ac-repair", "Routine service / gas refill", "gas,refill,service,cleaning,servicing,maintenance,filter", "Routine servicing and gas top-up", 500, 1800, 90, 0, false),
            new SeedRule("ac-repair", "Other AC issue", "", "General AC fault - needs on-site inspection", 500, 1500, 60, 0, true),
            new SeedRule("carpentry", "Door won't close / hinge issue", "door,hinge,jammed,stuck,misaligned,won't close,wont close,lock,latch", "Misaligned door or loose hinges", 300, 900, 45, 1, false),
            new SeedRule("carpentry", "Broken or wobbly furniture", "broken,chair,table,wobbly,wobble,crack,cracked,bed,sofa", "Joint failure or damaged furniture frame", 400, 1500, 75, 1, false),
            new SeedRule("carpentry", "Cabinet / wardrobe / drawer", "wardrobe,cabinet,drawer,shelf,shelves,kitchen cabinet,channel,hinges", "Faulty drawer channel or cabinet fitting", 400, 1600, 90, 0, false),
            new SeedRule("carpentry", "Termite or wood damage", "termite,rot,wood damage,swollen,moisture,warped,pest", "Termite or moisture damage to woodwork", 800, 3500, 150, 5, false),
            new SeedRule("carpentry", "Assembly or installation", "install,assembly,assemble,mount,fit,new,curtain rod", "Furniture assembly or fixture installation", 300, 1200, 60, 0, false),
            new SeedRule("carpentry", "Other carpentry work", "", "General carpentry work - needs on-site inspection", 300, 1200, 60, 0, true));

    private static final List<Tech> TECHNICIANS = List.of(
            new Tech("Rajesh Kumar", "rajesh@serviceflow.com", "9810000001", "Jalandhar", List.of("electrical"), 350, 12,
                    "Licensed electrician with 12 years of experience in residential wiring, MCB panels and fan repair.", "verified", true, "Aadhaar", "XXXX-XXXX-1201"),
            new Tech("Amandeep Singh", "amandeep@serviceflow.com", "9810000002", "Jalandhar", List.of("plumbing"), 300, 8,
                    "Plumber specialising in leak detection, bathroom fittings and geyser installation.", "verified", true, "Aadhaar", "XXXX-XXXX-1202"),
            new Tech("Harpreet Sharma", "harpreet@serviceflow.com", "9810000003", "Ludhiana", List.of("ac-repair", "electrical"), 500, 10,
                    "HVAC technician for split and window ACs. Gas refill, PCB repair and annual maintenance contracts.", "verified", true, "Driving Licence", "PB10-2014-5521"),
            new Tech("Gurpreet Gill", "gurpreet@serviceflow.com", "9810000004", "Jalandhar", List.of("carpentry"), 400, 15,
                    "Master carpenter - modular wardrobes, door fitting, furniture repair and polishing.", "verified", false, "Aadhaar", "XXXX-XXXX-1204"),
            new Tech("Manpreet Kaur", "manpreet@serviceflow.com", "9810000005", "Patiala", List.of("plumbing", "carpentry"), 320, 5,
                    "Handy all-rounder for plumbing fixes and light carpentry work.", "verified", true, "Voter ID", "XYZ1234567"),
            new Tech("Sandeep Verma", "sandeep@serviceflow.com", "9810000006", "Jalandhar", List.of("ac-repair"), 450, 3,
                    "Newly joined AC technician - awaiting verification.", "pending", true, "Aadhaar", "XXXX-XXXX-1206"),
            new Tech("Vikram Chauhan", "vikram@serviceflow.com", "9810000007", "Chandigarh", List.of("electrical"), 300, 2,
                    "Electrician - ID submission was incomplete.", "rejected", true, "PAN", "ABCDE1234F"));

    private static final List<Customer> CUSTOMERS = List.of(
            new Customer("Neha Arora", "neha@example.com", "9820000001", "Jalandhar"),
            new Customer("Arjun Mehta", "arjun@example.com", "9820000002", "Ludhiana"));

    private static final Map<String, List<Rev>> REVIEWS = new LinkedHashMap<>();

    static {
        REVIEWS.put("rajesh@serviceflow.com", List.of(new Rev(5, "Fixed the tripping MCB in under an hour. Very professional."),
                new Rev(4, "On time and fair price."), new Rev(5, "Explained the fault clearly before starting.")));
        REVIEWS.put("amandeep@serviceflow.com", List.of(new Rev(5, "Found a hidden leak other plumbers missed."), new Rev(4, "Neat work, cleaned up afterwards.")));
        REVIEWS.put("harpreet@serviceflow.com", List.of(new Rev(5, "AC cooling like new after the gas refill."),
                new Rev(5, "Honest diagnosis, no unnecessary parts replaced."), new Rev(4, "Good service, slightly late.")));
        REVIEWS.put("gurpreet@serviceflow.com", List.of(new Rev(5, "Wardrobe fitting was flawless.")));
    }

    private final AppProperties props;
    private final UserRepository users;
    private final ServiceCategoryRepository categories;
    private final DiagnosisRuleRepository rules;
    private final TechnicianProfileRepository profiles;
    private final BookingRepository bookings;
    private final ReviewRepository reviews;
    private final SavedTechnicianRepository saved;
    private final PasswordEncoder encoder;
    private final FieldCrypto crypto;
    private final RatingService ratings;

    public DemoDataSeeder(AppProperties props, UserRepository users, ServiceCategoryRepository categories, DiagnosisRuleRepository rules,
                          TechnicianProfileRepository profiles, BookingRepository bookings, ReviewRepository reviews,
                          SavedTechnicianRepository saved, PasswordEncoder encoder, FieldCrypto crypto, RatingService ratings) {
        this.props = props;
        this.users = users;
        this.categories = categories;
        this.rules = rules;
        this.profiles = profiles;
        this.bookings = bookings;
        this.reviews = reviews;
        this.saved = saved;
        this.encoder = encoder;
        this.crypto = crypto;
        this.ratings = ratings;
    }

    private User newUser(String name, String email, String phone, String city, String role, String passwordHash) {
        User u = new User();
        u.name = name;
        u.email = email;
        u.phone = phone;
        u.city = city;
        u.role = role;
        u.hashedPassword = passwordHash;
        return users.save(u);
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (props.isProduction() || !props.seedDemoData() || users.count() > 0) {
            return;
        }
        String adminHash = encoder.encode("Admin@123");
        String customerHash = encoder.encode("Customer@123");
        String techHash = encoder.encode("Tech@1234");

        Map<String, ServiceCategory> bySlug = new LinkedHashMap<>();
        for (Category c : CATEGORIES) {
            ServiceCategory sc = new ServiceCategory();
            sc.name = c.name();
            sc.slug = c.slug();
            sc.description = c.description();
            sc.icon = c.icon();
            bySlug.put(c.slug(), categories.save(sc));
        }
        for (SeedRule r : RULES) {
            DiagnosisRule rule = new DiagnosisRule();
            rule.categoryId = bySlug.get(r.category()).id;
            rule.symptom = r.symptom();
            rule.keywords = r.keywords();
            rule.diagnosis = r.diagnosis();
            rule.minPrice = r.min();
            rule.maxPrice = r.max();
            rule.estimatedMinutes = r.minutes();
            rule.priority = r.priority();
            rule.isDefault = r.isDefault();
            rules.save(rule);
        }

        newUser("Platform Admin", "admin@serviceflow.com", null, "Jalandhar", "admin", adminHash);
        List<User> customers = new ArrayList<>();
        for (Customer c : CUSTOMERS) {
            customers.add(newUser(c.name(), c.email(), c.phone(), c.city(), "customer", customerHash));
        }

        Map<String, TechnicianProfile> techByEmail = new LinkedHashMap<>();
        for (Tech t : TECHNICIANS) {
            User u = newUser(t.name(), t.email(), t.phone(), t.city(), "technician", techHash);
            TechnicianProfile p = new TechnicianProfile();
            p.user = u;
            p.bio = t.bio();
            p.city = t.city();
            p.baseRate = t.rate();
            p.experienceYears = t.years();
            p.isAvailable = t.available();
            p.verificationStatus = t.status();
            p.idDocumentType = t.idType();
            p.idDocumentNumber = crypto.encrypt(t.idNumber());
            p.verificationNote = t.status().equals("rejected") ? "ID photo unreadable - please resubmit." : null;
            p.categories = new HashSet<>(t.categories().stream().map(bySlug::get).toList());
            techByEmail.put(t.email(), profiles.save(p));
        }

        // completed bookings + reviews so ratings are derived from real data
        OffsetDateTime past = OffsetDateTime.now(ZoneOffset.UTC).minusDays(10);
        for (Map.Entry<String, List<Rev>> entry : REVIEWS.entrySet()) {
            TechnicianProfile tech = techByEmail.get(entry.getKey());
            Tech seed = TECHNICIANS.stream().filter(t -> t.email().equals(entry.getKey())).findFirst().orElseThrow();
            String slug = seed.categories().get(0);
            SeedRule rule = RULES.stream().filter(r -> r.category().equals(slug) && !r.isDefault()).findFirst().orElseThrow();
            List<Rev> revs = entry.getValue();
            for (int i = 0; i < revs.size(); i++) {
                User customer = customers.get(i % customers.size());
                Booking b = new Booking();
                b.customer = customer;
                b.technician = tech;
                b.category = bySlug.get(slug);
                b.problemDescription = "Sample completed job: " + rule.symptom();
                b.diagnosis = rule.diagnosis();
                b.estimatedMinPrice = rule.min();
                b.estimatedMaxPrice = rule.max();
                b.estimatedMinutes = rule.minutes();
                b.address = "Model Town, Main Market";
                b.city = customer.city != null ? customer.city : tech.city;
                b.scheduledAt = past.minusDays(i * 3L);
                b.status = "completed";
                bookings.save(b);

                Review review = new Review();
                review.bookingId = b.id;
                review.customer = customer;
                review.technicianId = tech.id;
                review.rating = revs.get(i).rating();
                review.comment = revs.get(i).comment();
                reviews.save(review);
            }
            reviews.flush();
            ratings.recompute(tech);
        }

        // a pending request and a trusted-list entry for the first customer
        TechnicianProfile rajesh = techByEmail.get("rajesh@serviceflow.com");
        Booking pending = new Booking();
        pending.customer = customers.get(0);
        pending.technician = rajesh;
        pending.category = bySlug.get("electrical");
        pending.problemDescription = "Breaker keeps tripping when the AC and microwave run together.";
        pending.diagnosis = "Overloaded circuit or faulty MCB/breaker";
        pending.estimatedMinPrice = 400;
        pending.estimatedMaxPrice = 1200;
        pending.estimatedMinutes = 60;
        pending.address = "House 14, Model Town";
        pending.city = "Jalandhar";
        pending.scheduledAt = OffsetDateTime.now(ZoneOffset.UTC).plusDays(2);
        pending.status = "pending";
        bookings.save(pending);

        SavedTechnician favourite = new SavedTechnician();
        favourite.customerId = customers.get(0).id;
        favourite.technicianId = rajesh.id;
        saved.save(favourite);

        log.info("Demo data loaded. Admin: admin@serviceflow.com / Admin@123 | Customers: neha@example.com, arjun@example.com / "
                + "Customer@123 | Technicians: rajesh@, amandeep@, harpreet@, gurpreet@, manpreet@ (verified), sandeep@ (pending), "
                + "vikram@ (rejected) @serviceflow.com / Tech@1234");
    }
}
