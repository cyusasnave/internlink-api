package rw.ac.ur.internlink.service;

import java.util.List;
import java.util.Optional;

/** Pick lists, so people choose instead of typing from memory. */
public final class Catalog {
    private Catalog() {
    }

    public static final List<String> DISTRICTS = List.of(
            "Gasabo", "Kicukiro", "Nyarugenge",
            "Burera", "Gakenke", "Gicumbi", "Musanze", "Rulindo",
            "Gisagara", "Huye", "Kamonyi", "Muhanga", "Nyamagabe", "Nyanza", "Nyaruguru", "Ruhango",
            "Bugesera", "Gatsibo", "Kayonza", "Kirehe", "Ngoma", "Nyagatare", "Rwamagana",
            "Karongi", "Ngororero", "Nyabihu", "Nyamasheke", "Rubavu", "Rusizi", "Rutsiro");

    public static final List<String> DEPARTMENTS = List.of(
            "Computer Science", "Information Systems", "Information Technology", "Computer Engineering");

    public static final List<String> SKILLS = List.of(
            "Python", "Java", "JavaScript", "TypeScript", "React", "Next.js", "Node.js", "Spring Boot",
            "PHP", "Laravel", "C", "C++", "C#", ".NET", "Kotlin", "Android", "Flutter", "Swift",
            "SQL", "PostgreSQL", "MySQL", "MongoDB", "Data analysis", "Excel", "Power BI", "Machine learning",
            "Networking", "Cisco", "Linux", "Cybersecurity", "Cloud (AWS)", "Docker", "Git",
            "UI/UX design", "Figma", "Technical support", "Project management", "Embedded systems", "IoT", "GIS");

    public static final List<String> INDUSTRIES = List.of(
            "Software", "Telecommunications", "Banking and finance", "Government", "NGO", "Health",
            "Education", "E-commerce", "Consulting", "Energy", "Media", "Other");

    public static Optional<String> match(List<String> list, String value) {
        if (value == null || value.isBlank()) {
            return Optional.empty();
        }
        return list.stream().filter(v -> v.equalsIgnoreCase(value.trim())).findFirst();
    }

    /** Returns the canonical spelling, or throws with a message naming the field. */
    public static String require(List<String> list, String value, String field) {
        return match(list, value).orElseThrow(() ->
                ApiException.badRequest("invalid_" + field, "Pick a " + field + " from the list."));
    }

    /** Skills from the list keep its spelling; others are trimmed and kept, so companies can ask for niche tools. */
    public static List<String> normalizeSkills(List<String> skills, int max) {
        if (skills == null) {
            return List.of();
        }
        return skills.stream()
                .filter(s -> s != null && !s.isBlank())
                .map(s -> match(SKILLS, s).orElse(s.trim()))
                .map(s -> s.length() > 60 ? s.substring(0, 60) : s)
                .distinct()
                .limit(max)
                .toList();
    }
}
