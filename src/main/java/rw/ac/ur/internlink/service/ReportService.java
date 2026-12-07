package rw.ac.ur.internlink.service;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rw.ac.ur.internlink.domain.*;
import rw.ac.ur.internlink.repo.*;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAccessor;
import java.util.List;
import java.util.function.Function;

/** CSV exports for the internship office. */
@Service
public class ReportService {

    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.of("Africa/Kigali"));

    private final ApplicationRepository applications;
    private final StudentProfileRepository students;
    private final CompanyRepository companies;
    private final InternshipRepository internships;

    public ReportService(ApplicationRepository applications, StudentProfileRepository students,
                         CompanyRepository companies, InternshipRepository internships) {
        this.applications = applications;
        this.students = students;
        this.companies = companies;
        this.internships = internships;
    }

    @Transactional(readOnly = true)
    public String export(String kind) {
        return switch (kind) {
            case "applications" -> applicationsCsv(applications.findAll(Sort.by(Sort.Direction.DESC, "updatedAt")));
            case "placements" -> applicationsCsv(applications.findAll(
                    (root, q, cb) -> cb.equal(root.get("status"), ApplicationStatus.ACCEPTED),
                    Sort.by(Sort.Direction.DESC, "updatedAt")));
            case "students" -> csv(List.of("Student number", "Name", "Email", "Department", "Year", "District",
                            "Phone", "Skills", "Has CV", "Profile %"),
                    students.findAll(Sort.by("id")), s -> List.of(s.getStudentNumber(), s.getUser().getFullName(),
                            s.getUser().getEmail(), str(s.getDepartment()), str(s.getYearOfStudy()), str(s.getDistrict()),
                            str(s.getPhone()), String.join("; ", s.getSkills()), s.getCvPath() != null ? "Yes" : "No",
                            String.valueOf(s.completion())));
            case "companies" -> csv(List.of("Company", "Contact", "Email", "Phone", "Industry", "District",
                            "Status", "Verified at", "Registered"),
                    companies.findAll(Sort.by("name")), c -> List.of(c.getName(), c.getUser().getFullName(),
                            c.getUser().getEmail(), str(c.getPhone()), str(c.getIndustry()), str(c.getDistrict()),
                            c.getVerificationStatus().name(), date(c.getVerifiedAt()), date(c.getCreatedAt())));
            case "internships" -> csv(List.of("Title", "Company", "District", "Work mode", "Months", "Paid",
                            "Stipend (RWF)", "Places", "Deadline", "Status", "Applications"),
                    internships.findAll(Sort.by(Sort.Direction.DESC, "createdAt")), i -> List.of(i.getTitle(),
                            i.getCompany().getName(), i.getDistrict(), i.getWorkMode().name(),
                            String.valueOf(i.getDurationMonths()), i.isPaid() ? "Yes" : "No", str(i.getStipendRwf()),
                            String.valueOf(i.getSlots()), i.getDeadline().toString(), i.getStatus().name(),
                            String.valueOf(applications.countByInternshipId(i.getId()))));
            default -> throw ApiException.notFound("There is no export called " + kind + ".");
        };
    }

    private String applicationsCsv(List<Application> rows) {
        return csv(List.of("Student number", "Student", "Email", "Department", "Internship", "Company", "Status",
                        "Interview", "Applied", "Updated"),
                rows, a -> List.of(a.getStudent().getStudentNumber(), a.getStudent().getUser().getFullName(),
                        a.getStudent().getUser().getEmail(), str(a.getStudent().getDepartment()),
                        a.getInternship().getTitle(), a.getInternship().getCompany().getName(), a.getStatus().name(),
                        date(a.getInterviewAt()), date(a.getCreatedAt()), date(a.getUpdatedAt())));
    }

    private static <T> String csv(List<String> header, List<T> rows, Function<T, List<String>> cells) {
        StringBuilder sb = new StringBuilder("\uFEFF");
        line(sb, header);
        rows.forEach(r -> line(sb, cells.apply(r)));
        return sb.toString();
    }

    private static void line(StringBuilder sb, List<String> cells) {
        for (int i = 0; i < cells.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            String v = cells.get(i) == null ? "" : cells.get(i);
            // Neutralise spreadsheet formulas.
            if (!v.isEmpty() && "=+-@".indexOf(v.charAt(0)) >= 0) {
                v = "'" + v;
            }
            if (v.contains(",") || v.contains("\"") || v.contains("\n") || v.contains("\r")) {
                v = "\"" + v.replace("\"", "\"\"") + "\"";
            }
            sb.append(v);
        }
        sb.append("\r\n");
    }

    private static String str(Object o) {
        return o == null ? "" : o.toString();
    }

    private static String date(TemporalAccessor t) {
        return t == null ? "" : DATE_TIME.format(t);
    }
}
