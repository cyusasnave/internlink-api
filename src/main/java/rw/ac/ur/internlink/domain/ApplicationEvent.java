package rw.ac.ur.internlink.domain;

import jakarta.persistence.*;

import java.time.Instant;

/** One step in an application's history; drives the status tracker. */
@Entity
@Table(name = "application_events")
public class ApplicationEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "application_id", nullable = false)
    private Application application;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ApplicationStatus status;

    @Column(columnDefinition = "text")
    private String note;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actor_id")
    private User actor;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    public ApplicationEvent() {
    }

    public ApplicationEvent(Application application, ApplicationStatus status, String note, User actor) {
        this.application = application;
        this.status = status;
        this.note = note;
        this.actor = actor;
    }

    public Long getId() { return id; }
    public Application getApplication() { return application; }
    public ApplicationStatus getStatus() { return status; }
    public String getNote() { return note; }
    public User getActor() { return actor; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
