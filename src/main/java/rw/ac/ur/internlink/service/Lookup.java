package rw.ac.ur.internlink.service;

import org.springframework.stereotype.Component;
import rw.ac.ur.internlink.domain.*;
import rw.ac.ur.internlink.repo.*;

/** Finds records for the signed-in user, with plain "not found" errors. */
@Component
public class Lookup {

    private final UserRepository users;
    private final StudentProfileRepository students;
    private final CompanyRepository companies;
    private final InternshipRepository internships;
    private final ApplicationRepository applications;

    public Lookup(UserRepository users, StudentProfileRepository students, CompanyRepository companies,
                  InternshipRepository internships, ApplicationRepository applications) {
        this.users = users;
        this.students = students;
        this.companies = companies;
        this.internships = internships;
        this.applications = applications;
    }

    public User user(Long id) {
        return users.findById(id).orElseThrow(() -> ApiException.notFound("We could not find that account."));
    }

    public StudentProfile studentByUser(Long userId) {
        return students.findByUserId(userId)
                .orElseThrow(() -> ApiException.notFound("We could not find your student profile."));
    }

    public StudentProfile student(Long id) {
        return students.findById(id).orElseThrow(() -> ApiException.notFound("We could not find that student."));
    }

    public Company companyByUser(Long userId) {
        return companies.findByUserId(userId)
                .orElseThrow(() -> ApiException.notFound("We could not find your company profile."));
    }

    public Company company(Long id) {
        return companies.findById(id).orElseThrow(() -> ApiException.notFound("We could not find that company."));
    }

    public Internship internship(Long id) {
        return internships.findById(id)
                .orElseThrow(() -> ApiException.notFound("We could not find that internship. It may have been removed."));
    }

    public Application application(Long id) {
        return applications.findById(id)
                .orElseThrow(() -> ApiException.notFound("We could not find that application."));
    }

    /** An internship owned by the given company user. */
    public Internship ownInternship(Long companyUserId, Long internshipId) {
        Internship i = internship(internshipId);
        if (!i.getCompany().getUser().getId().equals(companyUserId)) {
            throw ApiException.notFound("We could not find that internship.");
        }
        return i;
    }

    /** An application to one of the given company user's internships. */
    public Application companyApplication(Long companyUserId, Long applicationId) {
        Application a = application(applicationId);
        if (!a.getInternship().getCompany().getUser().getId().equals(companyUserId)) {
            throw ApiException.notFound("We could not find that application.");
        }
        return a;
    }

    /** An application sent by the given student user. */
    public Application studentApplication(Long studentUserId, Long applicationId) {
        Application a = application(applicationId);
        if (!a.getStudent().getUser().getId().equals(studentUserId)) {
            throw ApiException.notFound("We could not find that application.");
        }
        return a;
    }
}
