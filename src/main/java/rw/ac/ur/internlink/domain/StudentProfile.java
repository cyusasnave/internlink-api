package rw.ac.ur.internlink.domain;

import jakarta.persistence.*;

import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.Set;

@Entity
@Table(name = "student_profiles")
public class StudentProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(name = "student_number", nullable = false, unique = true)
    private String studentNumber;

    private String phone;
    private String gender;

    @Column(name = "date_of_birth")
    private LocalDate dateOfBirth;

    private String district;
    private String department;

    @Column(name = "year_of_study")
    private Integer yearOfStudy;

    @Column(columnDefinition = "text")
    private String bio;

    @Column(name = "linkedin_url")
    private String linkedinUrl;

    @Column(name = "github_url")
    private String githubUrl;

    @Column(name = "cv_path")
    private String cvPath;

    @Column(name = "cv_name")
    private String cvName;

    @Column(name = "cv_uploaded_at")
    private Instant cvUploadedAt;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "student_skills", joinColumns = @JoinColumn(name = "student_id"))
    @Column(name = "skill", nullable = false)
    private Set<String> skills = new LinkedHashSet<>();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    /** Completion in percent, counted over the fields a company needs to see. */
    public int completion() {
        int total = 9;
        int done = 0;
        if (notBlank(phone)) done++;
        if (notBlank(gender)) done++;
        if (dateOfBirth != null) done++;
        if (notBlank(district)) done++;
        if (notBlank(department)) done++;
        if (yearOfStudy != null) done++;
        if (notBlank(bio)) done++;
        if (!skills.isEmpty()) done++;
        if (notBlank(cvPath)) done++;
        return Math.round(done * 100f / total);
    }

    /** What a student must have before sending applications. */
    public boolean readyToApply() {
        return notBlank(department) && yearOfStudy != null && notBlank(phone) && !skills.isEmpty() && notBlank(cvPath);
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public String getStudentNumber() { return studentNumber; }
    public void setStudentNumber(String studentNumber) { this.studentNumber = studentNumber; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getGender() { return gender; }
    public void setGender(String gender) { this.gender = gender; }
    public LocalDate getDateOfBirth() { return dateOfBirth; }
    public void setDateOfBirth(LocalDate dateOfBirth) { this.dateOfBirth = dateOfBirth; }
    public String getDistrict() { return district; }
    public void setDistrict(String district) { this.district = district; }
    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }
    public Integer getYearOfStudy() { return yearOfStudy; }
    public void setYearOfStudy(Integer yearOfStudy) { this.yearOfStudy = yearOfStudy; }
    public String getBio() { return bio; }
    public void setBio(String bio) { this.bio = bio; }
    public String getLinkedinUrl() { return linkedinUrl; }
    public void setLinkedinUrl(String linkedinUrl) { this.linkedinUrl = linkedinUrl; }
    public String getGithubUrl() { return githubUrl; }
    public void setGithubUrl(String githubUrl) { this.githubUrl = githubUrl; }
    public String getCvPath() { return cvPath; }
    public void setCvPath(String cvPath) { this.cvPath = cvPath; }
    public String getCvName() { return cvName; }
    public void setCvName(String cvName) { this.cvName = cvName; }
    public Instant getCvUploadedAt() { return cvUploadedAt; }
    public void setCvUploadedAt(Instant cvUploadedAt) { this.cvUploadedAt = cvUploadedAt; }
    public Set<String> getSkills() { return skills; }
    public void setSkills(Set<String> skills) { this.skills = skills; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
