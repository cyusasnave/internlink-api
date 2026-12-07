package rw.ac.ur.internlink.seed;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import rw.ac.ur.internlink.config.AppProperties;
import rw.ac.ur.internlink.domain.*;
import rw.ac.ur.internlink.repo.*;
import rw.ac.ur.internlink.service.AuthService;
import rw.ac.ur.internlink.service.FileStorageService;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Creates the first super admin from ADMIN_EMAIL / ADMIN_PASSWORD, and, with SEED_DEMO=true on an empty
 * database, demo accounts and internships so the app can be tried at once.
 */
@Component
public class DataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);
    public static final String DEMO_PASSWORD_STUDENT = "Student@123";
    public static final String DEMO_PASSWORD_COMPANY = "Company@123";
    public static final String DEMO_PASSWORD_COORDINATOR = "Coordinator@123";

    private final AppProperties props;
    private final UserRepository users;
    private final StudentProfileRepository students;
    private final CompanyRepository companies;
    private final InternshipRepository internships;
    private final ApplicationRepository applications;
    private final ApplicationEventRepository events;
    private final ListItemRepository listItems;
    private final MessageRepository messages;
    private final AnnouncementRepository announcements;
    private final PasswordEncoder encoder;
    private final FileStorageService files;
    private final TransactionTemplate tx;

    public DataSeeder(AppProperties props, UserRepository users, StudentProfileRepository students,
                      CompanyRepository companies, InternshipRepository internships,
                      ApplicationRepository applications, ApplicationEventRepository events,
                      ListItemRepository listItems, MessageRepository messages,
                      AnnouncementRepository announcements, PasswordEncoder encoder, FileStorageService files,
                      PlatformTransactionManager transactionManager) {
        this.props = props;
        this.users = users;
        this.students = students;
        this.companies = companies;
        this.internships = internships;
        this.applications = applications;
        this.events = events;
        this.listItems = listItems;
        this.messages = messages;
        this.announcements = announcements;
        this.encoder = encoder;
        this.files = files;
        this.tx = new TransactionTemplate(transactionManager);
    }

    @Override
    public void run(ApplicationArguments args) {
        tx.executeWithoutResult(s -> seedAdmin());
        if (props.seed() != null && props.seed().demo() && companies.count() == 0) {
            tx.executeWithoutResult(s -> seedDemo());
            log.info("Demo data added. Sign in as student@ur.ac.rw / {}, company@inzira.rw / {}, coordinator@ur.ac.rw / {}",
                    DEMO_PASSWORD_STUDENT, DEMO_PASSWORD_COMPANY, DEMO_PASSWORD_COORDINATOR);
        }
    }

    private void seedAdmin() {
        AppProperties.Admin admin = props.admin();
        if (admin == null || blank(admin.email()) || blank(admin.password())) {
            log.warn("ADMIN_EMAIL or ADMIN_PASSWORD is not set, so no super admin was created.");
            return;
        }
        String email = AuthService.normalizeEmail(admin.email());
        if (users.existsByEmailIgnoreCase(email)) {
            return;
        }
        user(blank(admin.name()) ? "Super Admin" : admin.name(), email, admin.password(), Role.SUPER_ADMIN);
        log.info("Created super admin {}", email);
    }

    private void seedDemo() {
        user("Grace Uwase", "coordinator@ur.ac.rw", DEMO_PASSWORD_COORDINATOR, Role.COORDINATOR);

        Company inzira = company("Jean Bosco Niyonzima", "company@inzira.rw", "Inzira Systems", "Software", "Gasabo",
                "We build payment and logistics software for businesses across East Africa.", VerificationStatus.VERIFIED);
        Company akagera = company("Claudine Mukeshimana", "hr@akageradata.rw", "Akagera Data", "Consulting", "Kicukiro",
                "Data and analytics consultancy working with banks, health programmes and government agencies.",
                VerificationStatus.VERIFIED);
        Company kivu = company("Patrick Nsengimana", "ops@kivunetworks.rw", "Kivu Networks", "Telecommunications", "Rubavu",
                "Internet service provider connecting homes and businesses in the Western Province.", VerificationStatus.VERIFIED);
        company("Olivier Mugisha", "info@huyehealth.rw", "Huye Health Tech", "Health", "Huye",
                "Digital tools for district hospitals and health centres.", VerificationStatus.PENDING);

        StudentProfile aline = student("Aline Mukamana", "student@ur.ac.rw", "220012345", "Computer Science", 3, "Kicukiro",
                "0788123456", "Female", List.of("Python", "React", "SQL", "Git", "Data analysis"),
                "Third-year Computer Science student who enjoys building web apps and making sense of data.");
        StudentProfile eric = student("Eric Habimana", "eric@ur.ac.rw", "220098765", "Information Systems", 4, "Gasabo",
                "0788765432", "Male", List.of("Java", "Spring Boot", "PostgreSQL", "Docker"),
                "Final-year Information Systems student focused on backend services.");
        StudentProfile divine = student("Divine Iradukunda", "divine@ur.ac.rw", "221034567", "Computer Engineering", 3, "Huye",
                "0722345678", "Female", List.of("Networking", "Linux", "Cisco", "IoT"),
                "Computer Engineering student interested in networks and embedded systems.");

        LocalDate today = LocalDate.now();
        Internship swe = internship(inzira, "Software Engineering Intern", "Gasabo", WorkMode.ONSITE, 3, true, 150000, 3,
                today.plusDays(21), List.of("Java", "Spring Boot", "React", "Git"),
                "Join the payments team and ship features used by thousands of merchants.",
                "Build and test REST endpoints\nFix bugs reported by merchants\nReview code with a senior engineer",
                "Year 3 or 4 of a School of ICT programme\nComfortable with one programming language\nCurious and reliable");
        Internship frontend = internship(inzira, "Frontend Developer Intern", "Gasabo", WorkMode.HYBRID, 4, true, 120000, 2,
                today.plusDays(28), List.of("React", "TypeScript", "JavaScript", "Figma"),
                "Help redesign the merchant dashboard with our product designer.",
                "Build screens from Figma designs\nWrite component tests\nImprove page speed",
                "Know HTML, CSS and JavaScript\nSome React experience");
        Internship qa = internship(inzira, "Quality Assurance Intern", "Gasabo", WorkMode.ONSITE, 3, false, null, 2,
                today.plusDays(14), List.of("Git", "SQL", "JavaScript"),
                "Test new releases before they reach merchants and write clear bug reports.",
                "Write and run test cases\nAutomate simple checks\nReport bugs clearly",
                "Attention to detail\nGood written English");
        Internship mobile = internship(inzira, "Mobile Developer Intern", "Gasabo", WorkMode.HYBRID, 6, true, 150000, 1,
                today.plusDays(35), List.of("Flutter", "Kotlin", "Android", "Git"),
                "Work on the Inzira mobile app for delivery riders.",
                "Build app screens\nConnect screens to the API\nTest on low-end phones",
                "Some mobile development experience");
        Internship analyst = internship(akagera, "Data Analyst Intern", "Kicukiro", WorkMode.ONSITE, 6, true, 100000, 2,
                today.plusDays(10), List.of("Python", "SQL", "Excel", "Data analysis", "Power BI"),
                "Clean and analyse survey data for health and finance clients.",
                "Clean data sets\nBuild dashboards\nWrite short findings for clients",
                "Know Excel well\nSome Python or SQL");
        Internship ml = internship(akagera, "Machine Learning Intern", "Kicukiro", WorkMode.REMOTE, 4, false, null, 1,
                today.plusDays(30), List.of("Python", "Machine learning", "Data analysis"),
                "Prototype models that predict loan repayment for a microfinance client.",
                "Prepare training data\nTrain and compare models\nPresent results",
                "Python and basic statistics");
        Internship bi = internship(akagera, "Business Intelligence Intern", "Kicukiro", WorkMode.HYBRID, 3, true, 80000, 1,
                today.plusDays(18), List.of("Power BI", "Excel", "SQL"),
                "Build reporting dashboards for a district health programme.",
                "Model data in Power BI\nAutomate monthly reports",
                "Excel and SQL basics");
        Internship network = internship(kivu, "Network Support Intern", "Rubavu", WorkMode.ONSITE, 3, true, 90000, 3,
                today.plusDays(2), List.of("Networking", "Cisco", "Linux", "Technical support"),
                "Support our field team installing and maintaining customer connections.",
                "Configure routers and switches\nTroubleshoot customer issues\nDocument installations",
                "Networking fundamentals\nHappy to work in the field");
        Internship security = internship(kivu, "Cybersecurity Intern", "Nyarugenge", WorkMode.ONSITE, 6, true, 120000, 1,
                today.plusDays(25), List.of("Cybersecurity", "Linux", "Networking"),
                "Help the security team monitor and harden our network.",
                "Review firewall rules\nMonitor alerts\nWrite security guides for staff",
                "Linux basics\nInterest in security");
        Internship cloud = internship(kivu, "Cloud and DevOps Intern", "Rubavu", WorkMode.HYBRID, 6, true, 130000, 1,
                today.plusDays(40), List.of("Docker", "Linux", "Cloud (AWS)", "Git"),
                "Automate deployments for our customer portal.",
                "Write deployment scripts\nMonitor services\nImprove backups",
                "Linux and Git basics");

        Application a1 = application(aline, swe, ApplicationStatus.INTERVIEW, 12,
                List.of(ApplicationStatus.SUBMITTED, ApplicationStatus.UNDER_REVIEW, ApplicationStatus.INTERVIEW));
        a1.setInterviewAt(Instant.now().plus(5, ChronoUnit.DAYS).truncatedTo(ChronoUnit.HOURS));
        a1.setInterviewLocation("Inzira Systems office, KG 7 Ave, Kigali");
        a1.setShortlisted(true);
        application(aline, analyst, ApplicationStatus.UNDER_REVIEW, 8,
                List.of(ApplicationStatus.SUBMITTED, ApplicationStatus.UNDER_REVIEW));
        application(aline, qa, ApplicationStatus.SUBMITTED, 2, List.of(ApplicationStatus.SUBMITTED));
        application(eric, cloud, ApplicationStatus.ACCEPTED, 20, List.of(ApplicationStatus.SUBMITTED,
                ApplicationStatus.UNDER_REVIEW, ApplicationStatus.INTERVIEW, ApplicationStatus.ACCEPTED));
        application(eric, swe, ApplicationStatus.DECLINED, 15, List.of(ApplicationStatus.SUBMITTED,
                ApplicationStatus.UNDER_REVIEW, ApplicationStatus.DECLINED));
        application(divine, network, ApplicationStatus.SUBMITTED, 1, List.of(ApplicationStatus.SUBMITTED));

        listItems.save(new ListItem(aline, mobile));
        listItems.save(new ListItem(aline, frontend));

        message(a1, inzira.getUser(), "Hello Aline, thank you for applying. Can you bring a laptop to the interview?", 3);
        message(a1, aline.getUser(), "Hello, yes I will bring it. Thank you.", 2);

        Announcement welcome = new Announcement();
        welcome.setTitle("Applications for the 2027 internship season are open. Most deadlines fall in January.");
        welcome.setAudience(Audience.ALL);
        announcements.save(welcome);
        Announcement students2 = new Announcement();
        students2.setTitle("Upload your CV as a PDF before you send applications.");
        students2.setBody("Companies see your profile and CV together. Ask the internship office if you need help.");
        students2.setAudience(Audience.STUDENTS);
        announcements.save(students2);
    }

    private User user(String name, String email, String password, Role role) {
        User u = new User();
        u.setFullName(name);
        u.setEmail(email);
        u.setPasswordHash(encoder.encode(password));
        u.setRole(role);
        u.setEmailVerified(true);
        return users.save(u);
    }

    private Company company(String contact, String email, String name, String industry, String district,
                            String description, VerificationStatus status) {
        Company c = new Company();
        c.setUser(user(contact, email, DEMO_PASSWORD_COMPANY, Role.COMPANY));
        c.setName(name);
        c.setIndustry(industry);
        c.setDistrict(district);
        c.setDescription(description);
        c.setPhone("0788000000");
        c.setWebsite("https://example.com");
        c.setVerificationStatus(status);
        if (status == VerificationStatus.VERIFIED) {
            c.setVerifiedAt(Instant.now());
        }
        return companies.save(c);
    }

    private StudentProfile student(String name, String email, String number, String department, int year,
                                   String district, String phone, String gender, List<String> skills, String bio) {
        StudentProfile p = new StudentProfile();
        p.setUser(user(name, email, DEMO_PASSWORD_STUDENT, Role.STUDENT));
        p.setStudentNumber(number);
        p.setDepartment(department);
        p.setYearOfStudy(year);
        p.setDistrict(district);
        p.setPhone(phone);
        p.setGender(gender);
        p.setDateOfBirth(LocalDate.of(2003, 5, 14));
        p.setBio(bio);
        p.getSkills().addAll(skills);
        students.save(p);
        p.setCvPath(files.storeBytes("cv/demo-" + p.getId() + ".pdf", demoPdf(name)));
        p.setCvName(name.replace(' ', '_') + "_CV.pdf");
        p.setCvUploadedAt(Instant.now());
        return p;
    }

    private Internship internship(Company c, String title, String district, WorkMode mode, int months, boolean paid,
                                  Integer stipend, int slots, LocalDate deadline, List<String> skills,
                                  String description, String responsibilities, String requirements) {
        Internship i = new Internship();
        i.setCompany(c);
        i.setTitle(title);
        i.setDistrict(district);
        i.setWorkMode(mode);
        i.setDurationMonths(months);
        i.setPaid(paid);
        i.setStipendRwf(stipend);
        i.setSlots(slots);
        i.setDeadline(deadline);
        i.setStartDate(deadline.plusDays(30));
        i.getSkills().addAll(skills);
        i.setDescription(description);
        i.setResponsibilities(responsibilities);
        i.setRequirements(requirements);
        return internships.save(i);
    }

    private Application application(StudentProfile s, Internship i, ApplicationStatus status, int daysAgo,
                                    List<ApplicationStatus> history) {
        Instant start = Instant.now().minus(daysAgo, ChronoUnit.DAYS);
        Application a = new Application();
        a.setStudent(s);
        a.setInternship(i);
        a.setStatus(status);
        a.setCreatedAt(start);
        a.setUpdatedAt(start.plus(Duration.ofDays(Math.max(history.size() - 1, 0))));
        applications.save(a);
        for (int n = 0; n < history.size(); n++) {
            ApplicationEvent e = new ApplicationEvent(a, history.get(n), null, null);
            e.setCreatedAt(start.plus(Duration.ofDays(n)));
            events.save(e);
        }
        return a;
    }

    private void message(Application a, User sender, String body, int hoursAgo) {
        Message m = new Message(a, sender, body);
        m.setCreatedAt(Instant.now().minus(hoursAgo, ChronoUnit.HOURS));
        messages.save(m);
    }

    private static byte[] demoPdf(String name) {
        String text = "BT /F1 20 Tf 72 760 Td (" + name + " - CV) Tj 0 -32 Td /F1 12 Tf (Demo CV created by UR InternLink) Tj ET";
        String pdf = "%PDF-1.4\n"
                + "1 0 obj<</Type/Catalog/Pages 2 0 R>>endobj\n"
                + "2 0 obj<</Type/Pages/Kids[3 0 R]/Count 1>>endobj\n"
                + "3 0 obj<</Type/Page/Parent 2 0 R/MediaBox[0 0 595 842]/Contents 4 0 R/Resources<</Font<</F1 5 0 R>>>>>>endobj\n"
                + "4 0 obj<</Length " + text.length() + ">>stream\n" + text + "\nendstream endobj\n"
                + "5 0 obj<</Type/Font/Subtype/Type1/BaseFont/Helvetica>>endobj\n"
                + "trailer<</Root 1 0 R>>\n%%EOF\n";
        return pdf.getBytes(StandardCharsets.ISO_8859_1);
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }
}
