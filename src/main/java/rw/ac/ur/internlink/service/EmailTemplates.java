package rw.ac.ur.internlink.service;

import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;
import rw.ac.ur.internlink.config.AppProperties;
import rw.ac.ur.internlink.domain.ApplicationStatus;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Short, plain emails in English or French, matching the app's voice. */
@Component
public class EmailTemplates {

    public record Email(String subject, String text, String html) {
    }

    private static final ZoneId KIGALI = ZoneId.of("Africa/Kigali");

    private final String frontendUrl;

    public EmailTemplates(AppProperties props) {
        String url = props.frontendUrl() == null ? "http://localhost:3000" : props.frontendUrl();
        this.frontendUrl = url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    public String link(String path) {
        return frontendUrl + path;
    }

    private static boolean fr(String locale) {
        return "fr".equalsIgnoreCase(locale);
    }

    public Email verifyEmail(String locale, String name, String token) {
        String url = link("/verify-email?token=" + token);
        return fr(locale)
                ? build("Confirmez votre adresse e-mail", "Bonjour " + name + ",",
                "Confirmez votre adresse e-mail pour recevoir les nouvelles de vos candidatures.", "Confirmer mon e-mail", url,
                "Ce lien expire dans 48 heures.")
                : build("Confirm your email", "Hello " + name + ",",
                "Confirm your email address so you get news about your applications.", "Confirm my email", url,
                "This link expires in 48 hours.");
    }

    public Email resetPassword(String locale, String name, String token) {
        String url = link("/reset-password?token=" + token);
        return fr(locale)
                ? build("Choisissez un nouveau mot de passe", "Bonjour " + name + ",",
                "Quelqu'un a demandé un nouveau mot de passe pour votre compte UR InternLink.", "Choisir un mot de passe", url,
                "Ce lien expire dans 1 heure. Si ce n'était pas vous, ignorez cet e-mail.")
                : build("Choose a new password", "Hello " + name + ",",
                "Someone asked for a new password for your UR InternLink account.", "Choose a password", url,
                "This link expires in 1 hour. If this wasn't you, ignore this email.");
    }

    public Email statusChanged(String locale, String name, String title, String company, ApplicationStatus status,
                               Long applicationId) {
        String url = link("/student/applications/" + applicationId);
        String label = statusLabel(locale, status);
        return fr(locale)
                ? build(title + " : " + label, "Bonjour " + name + ",",
                "Votre candidature pour " + title + " chez " + company + " est maintenant : " + label + ".",
                "Voir ma candidature", url, null)
                : build(title + ": " + label, "Hello " + name + ",",
                "Your application for " + title + " at " + company + " is now: " + label + ".",
                "See my application", url, null);
    }

    public Email interviewScheduled(String locale, String name, String title, String company, Instant at,
                                    String location, Long applicationId) {
        String url = link("/student/applications/" + applicationId);
        String when = formatDateTime(locale, at);
        return fr(locale)
                ? build("Entretien avec " + company, "Bonjour " + name + ",",
                company + " vous invite à un entretien pour " + title + " le " + when + ", lieu : " + location + ".",
                "Voir les détails", url, null)
                : build("Interview with " + company, "Hello " + name + ",",
                company + " invites you to an interview for " + title + " on " + when + ", at " + location + ".",
                "See the details", url, null);
    }

    public Email newApplication(String locale, String name, String studentName, String title, Long applicationId) {
        String url = link("/company/applications/" + applicationId);
        return fr(locale)
                ? build("Nouvelle candidature : " + title, "Bonjour " + name + ",",
                studentName + " a postulé pour " + title + ".", "Voir la candidature", url, null)
                : build("New application: " + title, "Hello " + name + ",",
                studentName + " applied for " + title + ".", "See the application", url, null);
    }

    public Email applicationWithdrawn(String locale, String name, String studentName, String title) {
        return fr(locale)
                ? build("Candidature retirée : " + title, "Bonjour " + name + ",",
                studentName + " a retiré sa candidature pour " + title + ".", null, null, null)
                : build("Application withdrawn: " + title, "Hello " + name + ",",
                studentName + " withdrew their application for " + title + ".", null, null, null);
    }

    public Email companyVerified(String locale, String name, String company) {
        String url = link("/company/internships/new");
        return fr(locale)
                ? build(company + " est vérifiée", "Bonjour " + name + ",",
                "Le bureau des stages a vérifié " + company + ". Vous pouvez publier des stages.",
                "Publier un stage", url, null)
                : build(company + " is verified", "Hello " + name + ",",
                "The internship office verified " + company + ". You can post internships now.",
                "Post an internship", url, null);
    }

    public Email companyRejected(String locale, String name, String company, String note) {
        String reason = note == null || note.isBlank() ? "" : (fr(locale) ? " Motif : " : " Reason: ") + note;
        return fr(locale)
                ? build(company + " n'est pas vérifiée", "Bonjour " + name + ",",
                "Le bureau des stages n'a pas pu vérifier " + company + "." + reason
                        + " Mettez à jour votre profil puis contactez le bureau.", "Ouvrir mon profil",
                link("/company/profile"), null)
                : build(company + " is not verified", "Hello " + name + ",",
                "The internship office could not verify " + company + "." + reason
                        + " Update your profile, then contact the office.", "Open my profile",
                link("/company/profile"), null);
    }

    public Email welcomeStaff(String locale, String name, String role) {
        return fr(locale)
                ? build("Votre compte UR InternLink", "Bonjour " + name + ",",
                "Un compte " + role + " a été créé pour vous. Connectez-vous avec cette adresse e-mail.",
                "Se connecter", link("/login"), null)
                : build("Your UR InternLink account", "Hello " + name + ",",
                "A " + role + " account was created for you. Sign in with this email address.",
                "Sign in", link("/login"), null);
    }

    public static String statusLabel(String locale, ApplicationStatus status) {
        boolean f = fr(locale);
        return switch (status) {
            case SUBMITTED -> f ? "Envoyée" : "Submitted";
            case UNDER_REVIEW -> f ? "En cours d'examen" : "Under review";
            case INTERVIEW -> f ? "Entretien" : "Interview";
            case ACCEPTED -> f ? "Acceptée" : "Accepted";
            case DECLINED -> f ? "Refusée" : "Declined";
            case WITHDRAWN -> f ? "Retirée" : "Withdrawn";
        };
    }

    public static String formatDateTime(String locale, Instant at) {
        Locale l = fr(locale) ? Locale.FRENCH : Locale.ENGLISH;
        return DateTimeFormatter.ofPattern(fr(locale) ? "d MMMM yyyy 'à' HH:mm" : "d MMMM yyyy 'at' HH:mm", l)
                .withZone(KIGALI).format(at);
    }

    private Email build(String subject, String greeting, String body, String action, String url, String footnote) {
        StringBuilder text = new StringBuilder(greeting).append("\n\n").append(body).append("\n");
        if (action != null && url != null) {
            text.append("\n").append(action).append(": ").append(url).append("\n");
        }
        if (footnote != null) {
            text.append("\n").append(footnote).append("\n");
        }
        text.append("\nUR InternLink, School of ICT, University of Rwanda");

        String button = action == null || url == null ? "" :
                "<p style=\"margin:32px 0\"><a href=\"" + HtmlUtils.htmlEscape(url) + "\" style=\"background:#1B2126;color:#FFFFFF;"
                        + "padding:12px 24px;border-radius:999px;text-decoration:none;font-weight:500\">"
                        + HtmlUtils.htmlEscape(action) + "</a></p>";
        String foot = footnote == null ? "" : "<p style=\"color:#6B7378\">" + HtmlUtils.htmlEscape(footnote) + "</p>";
        String html = "<div style=\"font-family:Inter,Segoe UI,Arial,sans-serif;font-size:16px;line-height:24px;color:#1B2126;"
                + "max-width:560px;margin:0 auto;padding:32px 24px\">"
                + "<p style=\"font-family:Georgia,serif;font-size:22px;margin:0 0 32px\">UR InternLink</p>"
                + "<p>" + HtmlUtils.htmlEscape(greeting) + "</p><p>" + HtmlUtils.htmlEscape(body) + "</p>"
                + button + foot
                + "<p style=\"color:#6B7378;border-top:1px solid #EEF0F1;padding-top:16px;margin-top:32px\">"
                + "UR InternLink, School of ICT, University of Rwanda</p></div>";
        return new Email(subject, text.toString(), html);
    }
}
