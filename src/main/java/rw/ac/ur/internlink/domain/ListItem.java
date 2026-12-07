package rw.ac.ur.internlink.domain;

import jakarta.persistence.*;

import java.time.Instant;

/** An internship a student added to "My list", waiting to be sent as an application. */
@Entity
@Table(name = "list_items")
public class ListItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private StudentProfile student;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "internship_id", nullable = false)
    private Internship internship;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    public ListItem() {
    }

    public ListItem(StudentProfile student, Internship internship) {
        this.student = student;
        this.internship = internship;
    }

    public Long getId() { return id; }
    public StudentProfile getStudent() { return student; }
    public Internship getInternship() { return internship; }
    public Instant getCreatedAt() { return createdAt; }
}
